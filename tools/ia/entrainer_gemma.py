import subprocess
subprocess.run("pip install -q -U \"typing_extensions>=4.16.0\" \"transformers>=5.15.0,<5.24.0\" \"peft>=0.19.0\" \"bitsandbytes>=0.45.0\" \"accelerate>=1.4.0\"", shell=True, check=True)
subprocess.run("pip uninstall -y -q tensorflow", shell=True, check=True)
subprocess.run("pip install -q -U --pre \"tf-nightly\" \"litert-torch-nightly>=0.11.0.dev20261023\" \"litert-quantizer-nightly\" \"protobuf>=6.31.1\"", shell=True, check=True)
subprocess.run("pip uninstall -y -q litert-lm-nightly litert-lm-api-nightly litert-lm-builder-nightly", shell=True, check=True)
subprocess.run("pip install -q -U \"litert-lm>=0.20.1\" \"litert-lm-api>=0.20.1\" \"litert-lm-builder>=0.20.1\"", shell=True, check=True)
subprocess.run("pip install -q --force-reinstall --no-deps \"litert-lm-builder>=0.20.1\"", shell=True, check=True)

ESSAI = True
MODEL_ID = "google/gemma-4-E2B-it"
CONSIGNE = "Tu extrais ce qu'une personne a mangé ou bu. Une ligne par élément : nom ; nombre. Rien à extraire : aucun."

import json
lire = lambda f: [json.loads(l) for l in open(f, encoding="utf-8")]
train, val = lire("train.jsonl"), lire("val.jsonl")
if ESSAI: train, val = train[:200], val[:40]
print(len(train), len(val))

import torch
from transformers import AutoModelForMultimodalLM, AutoProcessor, BitsAndBytesConfig
from peft import LoraConfig, get_peft_model

tok = AutoProcessor.from_pretrained(MODEL_ID).tokenizer
quant = BitsAndBytesConfig(load_in_4bit=True, bnb_4bit_quant_type="nf4",
                           bnb_4bit_use_double_quant=True, bnb_4bit_compute_dtype=torch.float16)  # T4 : pas de bfloat16
model = AutoModelForMultimodalLM.from_pretrained(MODEL_ID, quantization_config=quant, device_map={"": 0})
# Pas de prepare_model_for_kbit_training : il repasse les grosses tables en 32 bits et sature le T4
model.gradient_checkpointing_enable()
model.enable_input_require_grads()
model = get_peft_model(model, LoraConfig(r=16, lora_alpha=32, lora_dropout=0.0, bias="none",
                       target_modules=r".*language_model.*\.(q_proj|k_proj|v_proj|o_proj)"))
model.config.use_cache = False
model.print_trainable_parameters()  # doit être non nul

def encoder(ex):
    messages = [{"role": "system", "content": CONSIGNE}, {"role": "user", "content": ex["phrase"]}]
    debut = tok.apply_chat_template(messages, tokenize=False, add_generation_prompt=True)
    tout = tok.apply_chat_template(messages + [{"role": "assistant", "content": ex["reponse"]}], tokenize=False)
    bos = tok.bos_token or ""
    if not debut.startswith(bos): debut, tout = bos + debut, bos + tout
    assert tout.startswith(debut), (debut, tout)
    ids = tok(tout, add_special_tokens=False).input_ids
    n = len(tok(debut, add_special_tokens=False).input_ids)
    return ids, [-100] * n + ids[n:]

def lot(exemples):
    codes = [encoder(e) for e in exemples]
    long = max(len(i) for i, _ in codes)
    pad = tok.pad_token_id if tok.pad_token_id is not None else tok.eos_token_id
    t = lambda l, v: torch.tensor([x + [v] * (long - len(x)) for x in l], device=0)
    ids = t([i for i, _ in codes], pad)
    masque = t([[1] * len(i) for i, _ in codes], 0)
    return dict(input_ids=ids, attention_mask=masque, labels=t([l for _, l in codes], -100))

print(tok.decode(encoder(train[0])[0]))  # à relire : consigne, phrase, réponse, fin de tour

import random
PASSES, TAILLE = 3, 8
params = [p for p in model.parameters() if p.requires_grad]
opt = torch.optim.AdamW(params, lr=2e-4)
scaler = torch.amp.GradScaler("cuda")
for passe in range(PASSES):
    model.train(); random.shuffle(train)
    for i in range(0, len(train), TAILLE):
        with torch.autocast("cuda", dtype=torch.float16):
            perte = model(**lot(train[i:i + TAILLE])).loss
        scaler.scale(perte).backward()
        scaler.step(opt); scaler.update(); opt.zero_grad()
        if i % (TAILLE * 25) == 0: print(passe, i, round(perte.item(), 4))
    model.eval()
    with torch.no_grad(), torch.autocast("cuda", dtype=torch.float16):
        print("validation", sum(model(**lot(val[i:i + TAILLE])).loss.item() for i in range(0, len(val), TAILLE)) / len(range(0, len(val), TAILLE)))
model.save_pretrained("adaptateur")

import gc
from peft import PeftModel
del model, opt, params; gc.collect(); torch.cuda.empty_cache()
base = AutoModelForMultimodalLM.from_pretrained(MODEL_ID, dtype=torch.bfloat16, low_cpu_mem_usage=True)
PeftModel.from_pretrained(base, "adaptateur").merge_and_unload().save_pretrained("fusion", safe_serialization=True)
AutoProcessor.from_pretrained(MODEL_ID).save_pretrained("fusion")
del base; gc.collect()

from litert_torch.generative.export_hf import export as export_hf
export_hf.export(
    model="fusion",
    output_dir="sortie",
    quantization_recipe="dynamic_wi4b32_afp32",
    vision_encoder_quantization_recipe="dynamic_wi8c_afp32",
    audio_encoder_quantization_recipe="dynamic_wi8c_afp32",
    task="multimodal_lm",
    export_vision_encoder=True,
    externalize_embedder=True,
    jinja_chat_template_override="litert-community/gemma-4-E2B-it-litert-lm",
    use_bool_mask=True,
    cache_length=2048,
    prefill_lengths=[128, 1024],
    use_v2=True,
)
import os; print(os.listdir("sortie"))
