# Выпуск релиза CoinPaper

Релизы собираются и подписываются локально. Приватный ключ и пароли не добавляются в Git, GitHub Actions или F-Droid.

## 1. Подготовка

1. Увеличьте `versionCode` и `versionName` в `app/build.gradle`.
2. Обновите версию в User-Agent в `CoinPaperWallpaperService.java`.
3. Добавьте `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` и перевод в `ru-RU/changelogs/`.
4. При необходимости обновите описания и скриншоты Fastlane.
5. Закоммитьте изменения и убедитесь, что рабочее дерево чистое:

```bash
git status --porcelain
```

В примерах ниже используются версия 3.6 и код 9. Для нового релиза замените их.

```bash
VERSION=3.6
VERSION_CODE=9
TAG="v$VERSION"
git tag -a "$TAG" -m "CoinPaper $VERSION"
```

Не переносите и не перезаписывайте опубликованный тег. Для исправления выпускайте новую версию с увеличенным `versionCode`.

## 2. Сборка

Используйте чистый тегированный коммит. Для текущего проекта подходят JDK 11, Gradle Wrapper и Android build-tools 33.0.2.

```bash
./gradlew clean lint assembleRelease
```

## 3. Подпись

Укажите путь к установленным build-tools. Пароли вводятся интерактивно и не сохраняются в истории shell.

```bash
BUILD_TOOLS=/path/to/android-sdk/build-tools/33.0.2
KEYSTORE="$PWD/.signing/coinpaper.jks"
read -rsp "Keystore password: " KEYSTORE_PASSWORD; echo
read -rsp "Key password: " KEY_PASSWORD; echo
export KEYSTORE_PASSWORD KEY_PASSWORD

UNSIGNED=app/build/outputs/apk/release/app-release-unsigned.apk
ALIGNED=app/build/outputs/apk/release/CoinPaper-aligned.apk
OUTPUT="$HOME/Downloads/CoinPaper.apk"

"$BUILD_TOOLS/zipalign" -f 4 "$UNSIGNED" "$ALIGNED"
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass env:KEYSTORE_PASSWORD \
  --key-pass env:KEY_PASSWORD \
  --out "$OUTPUT" "$ALIGNED"
rm "$ALIGNED"
unset KEYSTORE_PASSWORD KEY_PASSWORD
```

## 4. Проверка

```bash
"$BUILD_TOOLS/zipalign" -c 4 "$OUTPUT"
"$BUILD_TOOLS/apksigner" verify --verbose "$OUTPUT"
"$BUILD_TOOLS/aapt" dump badging "$OUTPUT" | sed -n '1,3p'
sha256sum "$OUTPUT"
```

Проверьте подпись v1/v2/v3 и соответствие `versionName` и `versionCode` выпускаемой версии.

## 5. Публикация

```bash
git push origin main
git push origin "$TAG"
gh release create "$TAG" "$OUTPUT" \
  --verify-tag \
  --title "CoinPaper $VERSION" \
  --notes-file "fastlane/metadata/android/en-US/changelogs/$VERSION_CODE.txt"
gh release view "$TAG"
```

Имя вложения должно оставаться `CoinPaper.apk`. Постоянная ссылка для конкретной версии:

```text
https://github.com/Dusec82/CoinPaperApp/releases/download/v3.6/CoinPaper.apk
```

Для последнего релиза:

```text
https://github.com/Dusec82/CoinPaperApp/releases/latest/download/CoinPaper.apk
```

## 6. F-Droid

В `fdroiddata` указывается полный хеш коммита релиза. Для автоматических обновлений используются теги:

```yaml
AutoUpdateMode: Version
UpdateCheckMode: Tags
```

Если воспроизводимая сборка настроена, версионированный URL для `Binaries` будет:

```text
https://github.com/Dusec82/CoinPaperApp/releases/download/v%v/CoinPaper.apk
```

Приватный ключ в F-Droid передавать не нужно.
