---
name: dependabot-triage
description: Triages Dependabot PRs for DiabetCare Confident: classifies patch/minor/major/actions-only, keeps one concern per PR and routes toolchain bumps to dependency-advisor. Use when Dependabot opens a PR or when reviewing a dependency upgrade PR.
---

# Dependabot Triage

## Config

[.github/dependabot.yml](../../../.github/dependabot.yml): Gradle (groups `androidx`, `kotlin`) + GitHub Actions, weekly, PRs target **`develop/integration`**. Branch protection requires the `build` CI check.

## Rules

1. **One concern per PR**: never mix a Dependabot bump with feature work.
2. **AGP / Gradle / Kotlin / compileSdk bumps**: run `dependency-advisor` first.
3. **GitHub Actions major bumps**: read the release notes for breaking inputs; CI on the PR is the check.
4. **Security-relevant libs** (SQLCipher, ML Kit, LLM runtime, crypto): read the changelog even for minor bumps.

## Workflow

1. `gh pr list --author app/dependabot` then `gh pr view <N>` and `gh pr checks <N>`.
2. Classify: **patch** / **minor** / **major** / **actions-only**.
3. CI green + patch/minor/actions → merge (`gh pr merge <N> --squash`) only after the user agrees.
4. CI red → read the log (`gh run view --log-failed`), then fix on the same branch or defer.

## Output

| PR | Type | CI | Risk | Recommendation |
|----|------|----|------|----------------|
| #N | minor | ✓ | low/medium/high | merge / defer / needs advisor |
