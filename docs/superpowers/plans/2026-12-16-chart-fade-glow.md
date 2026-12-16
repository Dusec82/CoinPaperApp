# Chart Fade and Glow Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** Заменить однородную заливку на растворение и добавить энергоэффективное свечение линии как отдельный стиль.

**Architecture:** Существующий `Canvas`/`Path` рендерер получает статический `LinearGradient` и дополнительные полупрозрачные штрихи. Настройки продолжают использовать `chart_style`; старое значение `filled` остаётся совместимым, новое значение `glow` выбирает свечение.

**Tech Stack:** Java 11, Android Canvas API, Gradle Android Plugin, minSdk 23.

**Spec:** `docs/superpowers/specs/2026-12-16-chart-fade-glow-design.md`

## Global Constraints

- Не добавлять зависимости, анимацию, размытие, таймеры или сетевые запросы.
- Сохранить обычную линию, отметки экстремумов и текущую компоновку.
- Проект не содержит тестовой инфраструктуры; проверка — полный Android Lint и release-сборка, затем проверка подписанного APK.

## Review Focus

- Старый `filled`: должен открыться как «Растворение» и не потерять выбор после обновления.
- Неизвестный ключ стиля: должен безопасно вернуться к обычной линии.
- Заливка: после отрисовки шейдер должен быть сброшен, чтобы не затронуть линию и подписи.
- Свечение: не должно создавать замкнутую область или использовать размытие.
- Оба стиля: переключение должно вызывать только `drawWallpaper()` с кешированными данными.

---

### Task 1: Рендеринг и выбор стилей

**Files:**
- Modify: `app/src/main/java/app/coinpaper/CoinPaperWallpaperService.java`
- Modify: `app/src/main/java/app/coinpaper/CoinPaperSettings.java`
- Modify: `app/src/main/java/app/coinpaper/MainActivity.java`
- Modify: `README.md`
- Modify: `app/build.gradle`

**Interfaces:**
- Consumes: существующий `chart_style`, `chartPath`, `chartFillPath`, `drawWallpaper()`.
- Produces: ключи `line`, `filled`, `glow`; три видимых варианта «Линия», «Растворение», «Свечение»; CoinPaper 3.6 (`versionCode 9`).

- [x] **Step 1: Зафиксировать базовую проверку**

Run: `./gradlew lint assembleRelease`
Expected: `BUILD SUCCESSFUL`; это подтверждает рабочую исходную ревизию. Отдельные новые тестовые файлы не создавать, поскольку проект их не использует.

- [x] **Step 2: Реализовать статические стили**

В `CoinPaperSettings` объявить константы трёх ключей. В движке хранить строковый стиль вместо `fillChart`; `filled` рисует `LinearGradient` с альфой примерно `0x2B → 0x14 → 0x00`, `glow` — три контура шириной `22/12/6 dp` с низкой альфой. После градиента сбросить шейдер. Основная линия остаётся белой шириной `3 dp`.

- [x] **Step 3: Обновить Spinner и документацию**

Сопоставить позиции `0/1/2` ключам `line/filled/glow`. Старое сохранённое `filled` выбирает позицию 1. Обновить README, описание стилей и версию до 3.6, включая User-Agent.

- [x] **Step 4: Проверить реализацию**

Run: `./gradlew lint assembleRelease && git diff --check`
Expected: `BUILD SUCCESSFUL`, отсутствие ошибок diff. Проверить diff на отсутствие новых сетевых вызовов в обработчике `KEY_CHART_STYLE`.

### Task 2: Подписанный APK и публикация

**Files:**
- Replace: `CoinPaper.apk`
- Create outside repository: `/home/dusec/Downloads/CoinPaper.apk`

**Interfaces:**
- Consumes: `app/build/outputs/apk/release/app-release-unsigned.apk` из Task 1 и существующий локальный ключ `.signing/coinpaper.jks`.
- Produces: подписанный CoinPaper 3.6 в Downloads и репозитории.

- [x] **Step 1: Выровнять, подписать и проверить APK**

Использовать существующие `zipalign` и `apksigner` из Android build-tools 33.0.2.
Expected: `zipalign -c` успешно; подпись v1/v2/v3 проверена; `aapt` сообщает `versionCode='9' versionName='3.6'`.

- [x] **Step 2: Скопировать APK и опубликовать**

Сравнить репозиторный APK с копией в Downloads через `cmp`, добавить только изменённые deliverable-файлы, выполнить `git diff --cached --check`, commit и push в `origin/main`.
Expected: рабочее дерево чистое, `origin/main` указывает на новый коммит.
