# README Localization Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Publish English and Russian README versions without changing the CoinPaper 3.7 release or F-Droid submission.

**Architecture:** Keep English in the default README and Russian in a linked companion file. Preserve the existing content and links in both languages.

**Tech Stack:** Markdown, Git, GitHub.

**Spec:** `docs/superpowers/specs/2026-12-17-readme-localization-design.md`

## Global Constraints

- Documentation only; no application, APK, tag, release, or F-Droid metadata changes.
- `README.md` is English; `README.ru.md` is Russian.
- Both files link to each other.

## Review Focus

- A reader must retain the direct APK installation link in both languages.
- A reader must retain build and release-process links in both languages.
- No existing feature or data-source disclosure may disappear during translation.

---

### Task 1: Localize the README

**Files:**
- Modify: `README.md`
- Create: `README.ru.md`
- Create: `docs/superpowers/specs/2026-12-17-readme-localization-design.md`
- Create: `docs/superpowers/plans/2026-12-17-readme-localization.md`

**Interfaces:**
- Consumes: existing Russian `README.md` content.
- Produces: linked English and Russian Markdown documents.

- [ ] **Step 1: Run the documentation checks before implementation**

Run: `test -f README.ru.md && grep -q 'README.ru.md' README.md && grep -q '## Features' README.md`
Expected: FAIL because the Russian companion and English sections do not exist yet.

- [ ] **Step 2: Create both localized README files**

Translate all sections of the current README into English in `README.md`, preserve the Russian content in `README.ru.md`, and add mutual language links at the top.

- [ ] **Step 3: Verify completeness and formatting**

Run: `test -f README.ru.md && grep -q 'README.ru.md' README.md && grep -q 'README.md' README.ru.md && grep -q '## Features' README.md && grep -q '## Возможности' README.ru.md && grep -q 'releases/latest/download/CoinPaper.apk' README.md && grep -q 'releases/latest/download/CoinPaper.apk' README.ru.md && grep -q 'RELEASING.md' README.md && grep -q 'RELEASING.md' README.ru.md && grep -q 'CoinGecko' README.md && grep -q 'Coinbase' README.md && grep -q 'CoinGecko' README.ru.md && grep -q 'Coinbase' README.ru.md && git diff --check`
Expected: exit status 0 with no output.

- [ ] **Step 4: Commit and push the documentation change**

```bash
git add README.md README.ru.md docs/superpowers/specs/2026-12-17-readme-localization-design.md docs/superpowers/plans/2026-12-17-readme-localization.md
git commit -m "docs: add English README"
git push origin main
```

Expected: GitHub `main` contains both localized files; tag `v3.7` and F-Droid MR !62652 remain unchanged.
