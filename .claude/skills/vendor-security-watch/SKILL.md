---
name: vendor-security-watch
description: Monitors Android, AGP, Gradle, Kotlin, Compose, on-device AI (MediaPipe/Gemma, ML Kit, TFLite), SQLCipher and Dexcom G7 changes plus security advisories (CVEs) for DiabetCare Confident, and classifies real impact (do now / plan / ignore). Use when running a weekly vendor or security watch, before a release, or when the user asks what changed upstream or which CVEs affect the repo.
disable-model-invocation: true
---

# Vendor & Security Watch

## Modes

| Mode | Output |
|------|--------|
| `vendor` (default) | Impact bulletin: Do now / Plan / Ignore |
| `security` | CVE priority table |
| `delta` | Same, only items newer than the last run |

No file edits; upgrades go through `dependency-advisor`.

## Step 1 — Inventory

Read effective versions (never guess): `gradle/libs.versions.toml`, `**/build.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties`. Also `gh api repos/{owner}/{repo}/dependabot/alerts`.

## Step 2 — Collect

| Source | Vendor | Security |
|--------|--------|----------|
| Android / Jetpack release notes, Android security bulletins | ✓ | ✓ |
| AGP, Gradle, Kotlin release notes | ✓ | ✓ |
| MediaPipe / Google AI Edge, ML Kit, TFLite | ✓ | ✓ |
| SQLCipher, AndroidX Security / Keystore | ✓ | ✓ |
| Dexcom G7 companion-mode / Bluetooth behaviour changes | ✓ | |
| GitHub advisories for declared dependencies | | ✓ |

## Step 3 — Classify (real impact only)

- **Vendor:** breaking change, deprecation, SDK/tooling compatibility, behaviour change.
- **Security:** severity, exploitability *in this app* (local-only, no INTERNET permission), exposure (build-time vs runtime) → `Critical` / `Important` / `Minor`.
- Drop anything with no concrete effect.

## Output

**vendor**: summary (3–5 lines) · Do now · Plan · Ignore · sources (links).

**security**:

| Advisory | Component | Severity | Exposure | Fix path |
|----------|-----------|----------|----------|----------|

## Rules

- Cite a source for every important point; do not invent versions.
- Never paste tokens or real health data into bulletins.
