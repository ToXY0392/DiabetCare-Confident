---
name: dependency-advisor
description: Analyzes AGP, Gradle, Kotlin, JDK, compileSdk and library versions in DiabetCare Confident, checks the compatibility matrix and proposes a safe small-PR upgrade plan with rollback. Use when planning a dependency or toolchain upgrade, before merging a major Dependabot bump, or when checking whether a tooling combination is supported.
disable-model-invocation: true
---

# Dependency Advisor

## Inputs

- `gradle/libs.versions.toml` (every dependency and plugin version)
- `build.gradle.kts` (shared library config, compileSdk), `app/build.gradle.kts`, `**/build.gradle.kts`
- `gradle/wrapper/gradle-wrapper.properties`
- `README.md` (prerequisites)

## Step 1 — Current state

Record effective AGP, Gradle, Kotlin, JDK (CI: Temurin 21; local: Android Studio JBR), compile/target/min SDK, Compose BOM. Read the files, never guess.

## Step 2 — Compatibility

Check each combination against official tables (AGP ↔ Gradle ↔ Kotlin ↔ compileSdk; AAR metadata minimums such as Compose requiring compileSdk 37.1):

| Status | Meaning |
|--------|---------|
| `Valid` | Officially supported |
| `Risk` | Works outside the documented range — add a mitigation |
| `Unsupported` | Must change before release |

## Step 3 — Upgrade plan

One theme per PR (`chore/deps-*` → `develop/integration`), low-risk order: Kotlin → AGP → Gradle wrapper → libraries. If compileSdk changes, update the CI `sdkmanager` line in `.github/workflows/ci.yml` too.

Each step: reason · target · validation (`./gradlew build`) · rollback (revert the PR).

## Output

Current state · matrix · recommended target · plan by PR · validation · rollback.

## Rules

- Give the reason for each upgrade; avoid large jumps.
- Never mix an upgrade with feature work.
