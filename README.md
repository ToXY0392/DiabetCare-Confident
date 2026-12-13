<div align="center">

# DiabetCare Confident

### Living with diabetes, simply.

**English** · [Français](README.fr.md)

<img alt="In development" src="https://img.shields.io/badge/status-in%20development-F2B705?style=for-the-badge">
<img alt="100% local" src="https://img.shields.io/badge/data-100%25%20local-34A853?style=for-the-badge">
<img alt="Dexcom G7" src="https://img.shields.io/badge/sensor-Dexcom%20G7-C0CA33?style=for-the-badge">
<img alt="Omnipod 5" src="https://img.shields.io/badge/PDM-Omnipod%205-7CB342?style=for-the-badge">
<img alt="Not a medical device" src="https://img.shields.io/badge/not%20a-medical%20device-EA4335?style=for-the-badge">

</div>

> [!CAUTION]
> **⚕️ Not a medical device.**
> The app is a thinking aid. It does not control the pump: **your PDM is the only one that decides** on any dose.
> It replaces neither your PDM nor the advice of your care team.

## 🩺 What the app does

DiabetCare Confident is an Android companion that **talks like a friend**: you say what you are eating, it estimates the carbs and gives you the dose your PDM should suggest.

> “I just ate a bag of chips.”
> “How much did it weigh?” — “150 g.”
> “That's about 77 g of carbs. Your PDM should suggest around 7 U.”

The app itself speaks French.

- 💬 **Conversation**: short, friendly and reassuring, never alarming.
- 🍽️ **Carbs** estimated from the Ciqual table, by weight, by portion or from a photo.
- 📡 **Glucose** read live from the **Dexcom G7** over Bluetooth, never typed in by hand.
- 🧮 **Dose** computed deterministically from your PDM settings; the AI only puts it into words.
- 🎉 **Unusual situations**: sport, parties, alcohol.

## 🔒 Your data stays with you

- 📍 Everything stays on the phone, in an **encrypted** database. The app has **no internet access**.
- 🚫 No account, no server, no ads, no analytics.
- 🗓️ Bounded memory: sensor readings 30 days, meals 90 days. No log to browse.
- 🔑 *Planned, off by default:* an online AI with **your own** API key (Gemini, Claude, OpenAI). Only the sentence you type would be sent, after a dedicated consent; never your glucose or settings.

## 🚧 Project status

| Step | Status |
|---|---|
| Onboarding, consent, encrypted storage | ✅ |
| Dexcom G7 reading (companion mode) | ✅ |
| PDM settings (manual entry or photo) | ✅ |
| Deterministic dose calculation | ✅ |
| Text assistant (meals, drinks, sport, reminders) | ✅ |
| Conversational interface, voice mode, "erase everything" | ✅ |
| Drinks and cocktails library (620 sourced drinks) | ✅ |
| Local AI (Gemma 4 E2B) to understand free sentences | 🧪 measured: 57/60 on the emulator |
| Several foods in one sentence | ⏳ |
| Optional personal API key | ⏳ |
| Test on a real phone | ⏳ |

Details: [PLAN.md](PLAN.md) (in French) and the GitHub Projects board.

## 📚 Data

Food carbohydrates: **Ciqual 2025** food composition table, ANSES (doi:10.57745/RDMHWY), Etalab Open Licence 2.0. Embedded extract: `feature/meal/src/main/assets/ciqual_glucides.csv`.
Branded products: extract of **Open Food Facts** (products sold in France with carbohydrates, scanned at least 5 times), © Open Food Facts contributors, Open Database License (ODbL). Embedded extract: `feature/meal/src/main/assets/off_glucides.csv`.

## ⚖️ License

No license: all rights reserved.

## 🛠️ Developers

<details>
<summary><b>Build from source</b></summary>

<br>

You need **JDK 17+** (the one bundled with Android Studio works) and the Android SDK `platforms;android-37.1`.

```bash
./gradlew build          # compile, unit tests, lint
./gradlew assembleDebug  # debug APK: app/build/outputs/apk/debug/
```

</details>

<details>
<summary><b>Project structure</b></summary>

<br>

| Module | Role |
|---|---|
| `app` | Navigation, onboarding |
| `core/model` | Entities (pure Kotlin) |
| `core/data` | Encrypted storage |
| `core/security` | Keystore, consent |
| `feature/cgm-bridge` | Dexcom G7 over Bluetooth (listen only) |
| `feature/pdm-scan` | PDM settings (manual entry or photo) |
| `feature/meal` | Ciqual food database, quantities, portions |
| `feature/dose` | Deterministic calculation, no screen (used by the assistant) |
| `feature/context` | Sport, parties, alcohol |
| `feature/assistant` | Conversation, then local AI and voice |
| `feature/charts` | Charts on demand |
| `design/` | Interface mockup |

</details>

<details>
<summary><b>Branches</b></summary>

<br>

- `main`: release, protected (PR + green CI).
- `develop/integration`: integration; working branches `feat/…`, `fix/…`, `design/…`.

</details>

<br>

<sub>Dexcom and Dexcom G7 are trademarks of Dexcom, Inc.; Omnipod 5 is a trademark of Insulet Corporation; Android is a trademark of Google LLC. This independent project is neither affiliated with nor endorsed by these companies.</sub>
