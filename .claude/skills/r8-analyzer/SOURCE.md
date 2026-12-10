# Source — r8-analyzer

| Field | Value |
|-------|-------|
| Upstream | [android/skills](https://github.com/android/skills/tree/34c494c3338b336e14c8b7af7f64da7c119a7884/performance/r8-analyzer) · `performance/r8-analyzer` |
| Pinned commit | `34c494c3338b336e14c8b7af7f64da7c119a7884` |
| Licence | Apache-2.0 (file in this folder) |
| Imported | 2026-11-26 · reviewed: SKILL.md read in full; scripts scanned for network, exec and delete calls |

## Local modifications

- inserted the "project overrides" block after the frontmatter
- added `disable-model-invocation: true` (manual only: network or long run)

## Updating

Re-fetch the folder at a new commit, re-read SKILL.md, re-apply the modifications above, bump the pinned commit here, then run `python3 scripts/dev/sync_skills.py` and `--lint`.
