---
name: repo-hygiene
description: Audits DiabetCare Confident git hygiene before a commit on this public repo: gitignore, secrets, keystores, real health data (glucose, PDM parameters, meal photos) in the diff, LF consistency. Use when about to commit, during cleanup, or when the user asks to clean the repository.
---

# Repo Hygiene

The repository is **public**: anything committed is published.

## Never commit

- `local.properties`, keystores (`*.jks`, `*.keystore`), `.vscode/`, `.idea/`
- Real health data: glucose values, PDM parameters (ICR, ISF, targets), doses, meal photos, screenshots showing them
- LLM / TFLite model files (`*.task`, `*.tflite`, `*.bin` > 1 MB): distributed separately
- `*.log`, `build/`, `.gradle/`, `.kotlin/`

## Pre-commit scan

```bash
git diff --cached --name-only
git diff --cached | grep -nEi 'mg/dl|mmol|sdk\.dir|password|token|BEGIN .*PRIVATE KEY'
```

Reject if staged paths match the list above, or if a hit is a real value (test fixtures must use obviously synthetic values).

## Commit identity

Commits use the GitHub noreply address (`git config user.email` in this repo). Never switch to a personal e-mail.

## LF

`.gitattributes` enforces LF (CRLF for `*.bat`). Watch for UTF-8 BOMs written by PowerShell 5 (`Set-Content`/`Out-File`): they break `libs.versions.toml`. Do not mass-reformat unrelated files.

## Output

Findings as **Critical** (must fix before commit) or **Cleanup** (`git rm --cached`).
