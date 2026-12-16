# README Localization Design

## Intent

Make the GitHub project accessible to international readers while preserving the existing Russian documentation.

## Goals and constraints

- Use English for `README.md` and Russian for `README.ru.md`.
- Add mutual language links at the top of both files.
- Preserve all existing installation, build, feature, license, and APK information.
- Change documentation only. Do not move tag `v3.7`, change release commit `d6c0b19c7399ea93967dda923737e9ff6ef91e38`, or modify F-Droid MR !62652.

## Approaches

- Two linked files, chosen: each language remains readable without duplicated sections.
- One bilingual file: avoids a new file but makes the page longer and harder to scan.
- English only: simpler but discards the existing Russian documentation.

## Implementation and verification

Translate the current README into English, move the Russian text to `README.ru.md`, add language links, then check required sections, links, and `git diff --check`. Commit and push only the documentation change to `main`.
