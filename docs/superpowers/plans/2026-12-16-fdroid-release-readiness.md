# F-Droid Release Readiness Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Подготовить лицензию, Fastlane и версионированный GitHub Release CoinPaper без публикации приватного ключа.

**Architecture:** Текстовые метаданные хранятся в стандартной Fastlane-структуре; изображения создаются из уже существующих ресурсов. Релиз выпускается локально через Android build-tools и GitHub CLI, а процесс документируется в `RELEASING.md`.

**Tech Stack:** Markdown, Fastlane metadata, Android Gradle Plugin, ImageMagick/librsvg для PNG, Git, GitHub CLI.

**Spec:** `docs/superpowers/specs/2026-12-16-fdroid-release-readiness-design.md`

## Global Constraints

- Не менять код и версию приложения 3.6 (`versionCode 9`).
- Не сохранять пароли, приватный ключ или APK в отслеживаемых исходниках.
- Краткие описания — до 80 символов без точки в конце; changelogs — до 500 символов.
- Не отправлять заявку в F-Droid в рамках этой задачи.

## Review Focus

- README не должен вести на удалённый из Git APK после публикации релиза.
- Fastlane `en-US` должен быть полным fallback, русская локаль — `ru-RU`.
- APK для релиза должен быть собран из подготовленного коммита и иметь версию 3.6/code 9.
- Тег `v3.6` и release asset должны быть общедоступны; имя файла — `CoinPaper.apk`.

---

### Task 1: Лицензия, метаданные и процесс

**Files:**
- Create: `LICENSE`, `RELEASING.md`, `fastlane/metadata/android/**`
- Modify: `README.md`, `.gitignore`
- Delete from Git: `CoinPaper.apk`

**Interfaces:**
- Produces: MIT-лицензию, Fastlane `en-US`/`ru-RU`, повторяемый локальный release workflow и ссылку `releases/latest/download/CoinPaper.apk`.

- [x] **Step 1:** Добавить MIT и Fastlane-тексты; сгенерировать PNG-иконку 512×512 и PNG-скриншот, проверить изображения и лимиты текста.
- [x] **Step 2:** Записать релизный процесс, обновить README и `.gitignore`, убрать корневой APK из Git.
- [x] **Step 3:** Проверить `git diff --check`, лимиты `wc -m`, размеры `magick identify` и полный `./gradlew lint assembleRelease`.

### Task 2: Публикация подготовки и релиза

**Files:**
- Create remotely: Git tag `v3.6`, GitHub Release `v3.6` с `CoinPaper.apk`.

**Interfaces:**
- Consumes: подготовленный коммит и существующий ignored `.signing/coinpaper.jks`.
- Produces: постоянный версионированный APK для пользователей и будущей F-Droid `Binaries` URL.

- [x] **Step 1:** Закоммитить и отправить подготовку в `origin/main`; собрать release из чистого коммита, выровнять, подписать и проверить APK.
- [x] **Step 2:** Создать и отправить annotated tag `v3.6`, создать GitHub Release с changelog и APK.
- [x] **Step 3:** Проверить публичные tag/release/asset, сравнить скачанный APK с локальным и убедиться в чистом `git status`.
