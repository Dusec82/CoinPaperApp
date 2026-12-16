# F-Droid Submission Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Подать CoinPaper в официальный каталог F-Droid через проверенный Merge Request в `fdroiddata`.

**Architecture:** Сначала выпускается неизменяемый тегированный релиз CoinPaper 3.7. Затем сборка проверяется инструментами F-Droid; при совпадении APK настраивается распространение с подписью разработчика. Заявка отправляется из форка `fdroiddata` после успешного lint и build.

**Tech Stack:** Android SDK 33, Java 11, Gradle Wrapper 7.6.4, Fastlane metadata, GitHub Releases, GitLab `fdroiddata`, `fdroidserver`.

**Spec:** `docs/superpowers/specs/2026-12-16-fdroid-release-readiness-design.md`, `RELEASING.md`, официальные Inclusion Policy и Quick Start Guide F-Droid.

## Global Constraints

- Не переносить и не перезаписывать опубликованные теги; новая версия — `3.7`, `versionCode 10`.
- Приватный ключ и пароли не добавлять в Git, GitHub Actions, GitLab или F-Droid.
- Не добавлять зависимости, рекламу, аналитику и проприетарные компоненты.
- Не менять application ID `app.coinpaper`.
- Не скрывать возможную метку `NonFreeNet` и короткую историю публичной разработки от ревьюеров.
- Если воспроизводимая сборка не достигается, остановиться и согласовать переход на подпись F-Droid до отправки заявки.

## Review Focus

- Тег `v3.7` обязан указывать на коммит с версией 3.7 и кодом 10; проверяется в Task 1 через `aapt dump badging` и `git show`.
- APK из GitHub и F-Droid должны быть совместимы по подписи; проверяется в Task 2 побайтовым сравнением после удаления подписи либо штатной проверкой `fdroid build`.
- Метаданные должны собирать именно опубликованный исходный коммит; проверяется в Task 3 через полный хеш и `fdroid checkupdates`.
- Сборка F-Droid не должна зависеть от локального ключа, кеша или машины разработчика; проверяется чистой сборкой в Task 2.
- Пользователи не должны получить скрытую смену источника данных или новое разрешение; проверяется сравнением манифеста и описания в Task 3.

---

### Task 1: Релиз CoinPaper 3.7

**Files:**
- Modify: `app/build.gradle`
- Modify: `app/src/main/java/app/coinpaper/MainActivity.java`
- Modify: `app/src/main/java/app/coinpaper/CoinPaperWallpaperService.java`
- Create: `fastlane/metadata/android/en-US/changelogs/10.txt`
- Create: `fastlane/metadata/android/ru-RU/changelogs/10.txt`
- Modify: `docs/superpowers/plans/2026-12-16-fdroid-submission.md`

**Interfaces:**
- Consumes: локальное отображение `BuildConfig.VERSION_NAME`, уже проверенное на телефоне.
- Produces: полный хеш коммита, тег `v3.7` и подписанный `CoinPaper.apk` для Tasks 2–3.

- [ ] **Step 1:** Установить `versionCode 10`, `versionName '3.7'`, обновить User-Agent до `CoinPaper/3.7` и добавить changelog об отображении версии.
- [ ] **Step 2:** Запустить `./gradlew clean lint assembleRelease`; ожидается `BUILD SUCCESSFUL` без ошибок lint.
- [ ] **Step 3:** Установить debug-сборку на подключённый телефон и проверить строку `Версия 3.7`, выбор настроек и открытие предпросмотра обоев.
- [ ] **Step 4:** Закоммитить релизные изменения, создать аннотированный тег `v3.7`, отправить `main` и тег в GitHub.
- [ ] **Step 5:** Пользователь интерактивно вводит пароли к существующему keystore; подписать APK по `RELEASING.md`, проверить zipalign, подпись, версию и SHA-256.
- [ ] **Step 6:** Опубликовать GitHub Release `v3.7` с вложением `CoinPaper.apk` и проверить скачивание по версионированному URL.

### Task 2: Воспроизводимая сборка F-Droid

**Files:**
- Create outside upstream repo: `fdroiddata/metadata/app.coinpaper.yml`
- Use: GitHub Release `v3.7/CoinPaper.apk`

**Interfaces:**
- Consumes: полный хеш релизного коммита и версионированный URL из Task 1.
- Produces: подтверждение воспроизводимости и SHA-256 сертификата разработчика для `AllowedAPKSigningKeys`.

- [ ] **Step 1:** Подготовить минимальный build block для `app.coinpaper` с `subdir: app`, `gradle: yes` и полным хешем релизного коммита.
- [ ] **Step 2:** Запустить официальный контейнер `fdroidserver`, затем `fdroid readmeta`, `fdroid rewritemeta app.coinpaper`, `fdroid lint app.coinpaper` и `fdroid build app.coinpaper`.
- [ ] **Step 3:** Добавить версионированный `Binaries` URL и проверить совпадение сборки с опубликованным APK.
- [ ] **Step 4:** При совпадении извлечь SHA-256 сертификата через `apksigner verify --print-certs` и добавить `AllowedAPKSigningKeys`; при несовпадении остановиться для выбора модели подписи.

### Task 3: Проверка обновлений и описания

**Files:**
- Modify outside upstream repo: `fdroiddata/metadata/app.coinpaper.yml`

**Interfaces:**
- Consumes: проверенный build block и данные подписи из Task 2.
- Produces: готовый к ревью metadata-файл.

- [ ] **Step 1:** Заполнить `Categories`, `License: MIT`, `WebSite`, `SourceCode`, `IssueTracker`, `Changelog`, `RepoType: git`, `Repo`, `AutoUpdateMode: Version`, `UpdateCheckMode: Tags`, `CurrentVersion: 3.7` и `CurrentVersionCode: 10`.
- [ ] **Step 2:** Запустить `fdroid checkupdates --allow-dirty app.coinpaper`, `fdroid lint app.coinpaper` и повторную сборку; ожидается отсутствие ошибок и незапланированных изменений версии.
- [ ] **Step 3:** Сверить Fastlane-описание с реальными возможностями и манифестом; отдельно указать ревьюерам CoinGecko/Coinbase и возможный `NonFreeNet`.

### Task 4: Merge Request

**Files:**
- Modify outside upstream repo: `fdroiddata/metadata/app.coinpaper.yml`

**Interfaces:**
- Consumes: успешные проверки Task 3 и GitLab-аккаунт пользователя.
- Produces: публичный Merge Request `New App: app.coinpaper`.

- [ ] **Step 1:** Определить GitLab username и настроить аутентификацию CLI либо выполнить операции через веб-интерфейс.
- [ ] **Step 2:** Создать форк `fdroiddata`, ветку `app.coinpaper`, закоммитить только metadata-файл и отправить ветку в форк.
- [ ] **Step 3:** Открыть Merge Request в `fdroiddata` с названием `New App: app.coinpaper`, ссылкой на GitHub, кратким описанием и результатами проверок.
- [ ] **Step 4:** Дождаться CI, исправить замечания и дать пользователю ссылку на заявку; после merge отслеживать сборку и появление в каталоге, не обещая немедленную публикацию.
