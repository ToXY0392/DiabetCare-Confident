# Gemma 3 270M entraînée à découper une phrase en « nom ; nombre » (Colab, GPU T4 gratuit).
# Dans le dossier de la session : train.jsonl, val.jsonl, test_nouvelles.tsv. Lancer : python entrainer_270m.py
# Jamais exécuté. Sortie : dossier sortie/ (.litertlm), note sur les 100 phrases de test dans le journal.
import subprocess

for commande in [
    'pip install -q -U "typing_extensions>=4.16.0" "transformers>=5.15.0,<5.24.0" "peft>=0.19.0"',
    "pip uninstall -y -q tensorflow",
    'pip install -q -U --pre "tf-nightly" "litert-torch-nightly>=0.11.0.dev20261023" "litert-quantizer-nightly" "protobuf>=6.31.1"',
    "pip uninstall -y -q litert-lm-nightly litert-lm-api-nightly litert-lm-builder-nightly",
    'pip install -q -U "litert-lm>=0.20.1" "litert-lm-api>=0.20.1" "litert-lm-builder>=0.20.1"',
    'pip install -q --force-reinstall --no-deps "litert-lm-builder>=0.20.1"',
]:
    subprocess.run(commande, shell=True, check=True)

import json, os, random, re, unicodedata
import torch
from transformers import AutoModelForCausalLM, AutoTokenizer
from peft import LoraConfig, get_peft_model

# Copie publique du modèle : les conditions d'utilisation Gemma de Google s'appliquent.
MODEL_ID = "unsloth/gemma-3-270m-it"
CONSIGNE = "Tu extrais ce qu'une personne a mangé ou bu. Une ligne par élément : nom ; nombre. Rien à extraire : aucun."
PASSES, TAILLE = 5, 16

lire = lambda f: [json.loads(l) for l in open(f, encoding="utf-8")]
train, val = lire("train.jsonl"), lire("val.jsonl")

tok = AutoTokenizer.from_pretrained(MODEL_ID)
model = AutoModelForCausalLM.from_pretrained(MODEL_ID, dtype=torch.float32, attn_implementation="eager").to(0)
model = get_peft_model(model, LoraConfig(r=32, lora_alpha=64, lora_dropout=0.0, bias="none",
                       target_modules=["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"]))
model.config.use_cache = False
model.print_trainable_parameters()

def messages(phrase):
    return [{"role": "system", "content": CONSIGNE}, {"role": "user", "content": phrase}]

def encoder(ex):
    debut = tok.apply_chat_template(messages(ex["phrase"]), tokenize=False, add_generation_prompt=True)
    tout = tok.apply_chat_template(messages(ex["phrase"]) + [{"role": "assistant", "content": ex["reponse"]}], tokenize=False)
    assert tout.startswith(debut), (debut, tout)
    ids = tok(tout, add_special_tokens=False).input_ids
    n = len(tok(debut, add_special_tokens=False).input_ids)
    return ids, [-100] * n + ids[n:]

def lot(exemples):
    codes = [encoder(e) for e in exemples]
    long = max(len(i) for i, _ in codes)
    t = lambda l, v: torch.tensor([x + [v] * (long - len(x)) for x in l], device=0)
    return dict(input_ids=t([i for i, _ in codes], tok.pad_token_id), attention_mask=t([[1] * len(i) for i, _ in codes], 0),
                labels=t([l for _, l in codes], -100))

opt = torch.optim.AdamW([p for p in model.parameters() if p.requires_grad], lr=2e-4)
entrainables = {n: p for n, p in model.named_parameters() if p.requires_grad}
meilleure, garde = float("inf"), None
for passe in range(PASSES):
    model.train(); random.shuffle(train)
    for i in range(0, len(train), TAILLE):
        model(**lot(train[i:i + TAILLE])).loss.backward()
        opt.step(); opt.zero_grad()
    model.eval()
    with torch.no_grad():
        pertes = [model(**lot(val[i:i + TAILLE])).loss.item() for i in range(0, len(val), TAILLE)]
    perte = sum(pertes) / len(pertes)
    print("validation", passe, round(perte, 4), flush=True)
    if perte < meilleure:
        meilleure, garde = perte, {n: p.detach().cpu().clone() for n, p in entrainables.items()}

with torch.no_grad():
    for n, p in entrainables.items(): p.copy_(garde[n])
print("validation retenue", round(meilleure, 4))

model = model.merge_and_unload()
model.config.use_cache = True
model.eval()

def elements(texte):
    def norm(s):
        s = "".join(c for c in unicodedata.normalize("NFD", s.lower()) if not unicodedata.combining(c))
        return re.sub(r"s\b", "", s).strip()
    res = []
    for ligne in texte.split("\n" if "\n" in texte else "|"):
        if ";" not in ligne: continue
        nom, nombre = ligne.split(";", 1)
        nombre = nombre.strip().replace(",", ".")
        try: nombre = float(nombre)
        except ValueError: nombre = None
        res.append((norm(nom), nombre))
    return sorted(res, key=str)

justes, rates = 0, []
tests = [l.rstrip("\n").split("\t") for l in open("test_nouvelles.tsv", encoding="utf-8")][1:]
for ligne in tests:
    phrase, attendu = ligne[0], ligne[1] if len(ligne) > 1 else ""
    entree = tok.apply_chat_template(messages(phrase), tokenize=False, add_generation_prompt=True)
    ids = tok(entree, add_special_tokens=False, return_tensors="pt").to(0)
    with torch.no_grad():
        sortie = model.generate(**ids, max_new_tokens=80, do_sample=False)
    texte = tok.decode(sortie[0][ids.input_ids.shape[1]:], skip_special_tokens=True).strip()
    if elements(texte) == elements(attendu): justes += 1
    else: rates.append(f"{phrase} -> {texte!r}")
print(f"NOTE {justes} / {len(tests)}")
for r in rates[:10]: print("RATE", r)

model.save_pretrained("fusion270", safe_serialization=True)
tok.save_pretrained("fusion270")
from litert_torch.generative.export_hf import export as export_hf
export_hf.export(model="fusion270", output_dir="sortie270", quantization_recipe="dynamic_wi8_afp32")
for f in os.listdir("sortie270"):
    print("FICHIER", f, round(os.path.getsize(os.path.join("sortie270", f)) / 1e6), "Mo")
