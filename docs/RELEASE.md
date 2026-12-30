# Выпуск релиза mapsd3

Документ описывает, как собирается, подписывается и публикуется релиз приложения.

## Текущий релиз

| Параметр | Значение |
| --- | --- |
| Версия | `1.0.0` (`versionName = "1.0.0"`) |
| `versionCode` | `1` |
| `applicationId` / `namespace` | `com.mapsd3` |
| Тег | `v1.0.0` |
| GitHub Release | <https://github.com/Exeshn1k/mapsd3/releases/tag/v1.0.0> |
| minSdk / targetSdk / compileSdk | 26 / 37 / 37.2 |
| R8 | `isMinifyEnabled = true`, `isShrinkResources = true` |
| Подпись APK | APK Signature Scheme v2 + v3 (v1 отключён, т.к. minSdk 26) |
| Сертификат подписи | `CN=mapsd3, OU=Mobile, O=mapsd3, L=Moscow, C=RU` |
| SHA-256 сертификата | `5597bd7e7717c469f07a3ca49951b14d3712cc92b7e6429ba77feb8532bddb39` |
| Действителен до | 2054-05-17 |

### Ассеты релиза

| Файл | Размер | SHA-256 |
| --- | --- | --- |
| `mapsd3-1.0.0.apk` | 1 659 953 Б | `56cbf1d8f80ff4264cabfcac6cd1736feb2ba6dd6d8b6f251ec48ca0faf54a04` |
| `mapsd3-1.0.0.aab` | 4 261 380 Б | `f0fc2c9ead3b99d0268e9186d9912d83b49a125b18c77e4d21caea5b3e080486` |
| `mapping-1.0.0.zip` | 2 749 134 Б | `f9de900d2602d9399aa03221049020b3f66b0070b4f2abcb45d1e54b38ec5ef9` |
| `SHA256SUMS.txt` | — | содержит суммы трёх файлов выше |

`mapping-1.0.0.zip` — R8 mapping для расшифровки стектрейсов релизной сборки (не нужен для установки).

## Ключ подписи

Релиз подписан ключом `mapsd3` (RSA 4096, alias `mapsd3`). **Keystore и пароли не хранятся в репозитории** и не должны туда попадать:

- `.gitignore` исключает `keystore.properties`, `*.jks`, `*.keystore`, `*.p12`, `release/`;
- в текущем окружении keystore и `keystore.properties` лежат в `C:\Users\admin\Documents\mapsd3-release\` (вне репозитория);
- root-файл `keystore.properties` (тоже игнорируется git) содержит абсолютный путь к `.jks` и пароли и читается `app/build.gradle.kts`;
- **сделайте резервную копию** `.jks` и паролей в защищённом месте. Без того же ключа невозможно выпустить обновление с тем же `applicationId` в Google Play; при утечке ключа злоумышленник сможет подписывать файлы от имени приложения.

Формат `keystore.properties`:

```properties
storeFile=C:/path/to/mapsd3-release.jks
storePassword=***
keyAlias=mapsd3
keyPassword=***
```

Если файла нет (например, в GitHub Actions), блок `signingConfigs.release` не создаётся, а `assembleRelease` собирает **неподписанный** APK — это используется в CI только для проверки R8 и shrinkResources.

Создание нового ключа (только если ключа ещё нет; для обновлений используйте существующий):

```powershell
keytool -genkeypair -v -keystore mapsd3-release.jks -alias mapsd3 `
  -keyalg RSA -keysize 4096 -validity 10000 `
  -dname "CN=mapsd3, OU=Mobile, O=mapsd3, L=Moscow, C=RU"
```

## Сборка релиза

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17.0.1"
$env:ANDROID_HOME = "D:\Android\Sdk"

# тесты, debug и подписанные release-артефакты
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease --no-daemon

# артефакты
# app\build\outputs\apk\release\app-release.apk
# app\build\outputs\bundle\release\app-release.aab
# app\build\outputs\mapping\release\mapping.txt
```

### Подготовка ассетов

```powershell
$rel = "release"   # каталог в .gitignore
New-Item -ItemType Directory -Force -Path $rel | Out-Null
Copy-Item app\build\outputs\apk\release\app-release.apk    "$rel\mapsd3-1.0.0.apk" -Force
Copy-Item app\build\outputs\bundle\release\app-release.aab "$rel\mapsd3-1.0.0.aab" -Force
Compress-Archive app\build\outputs\mapping\release\mapping.txt "$rel\mapping-1.0.0.zip" -Force

Get-ChildItem $rel -File |
  Where-Object Name -ne "SHA256SUMS.txt" |
  Sort-Object Name |
  ForEach-Object {
    "{0}  {1}" -f (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower(), $_.Name
  } | Set-Content "$rel\SHA256SUMS.txt" -Encoding ascii
```

## Проверка артефактов

```powershell
$bt = "D:\Android\Sdk\build-tools\37.0.0"
$apk = "release\mapsd3-1.0.0.apk"

# выравнивание и подпись (должны быть v2: true и v3: true)
& "$bt\zipalign.exe" -c -P 16 -v 4 $apk | Select-Object -Last 2
& "$bt\apksigner.bat" verify --verbose --print-certs $apk

# пакет, версия, название и точка входа
& "$bt\aapt2.exe" dump badging $apk | Select-String "^package:|^application-label:|^launchable-activity:"

# AAB подписан тем же ключом (jarsigner завершится с кодом 0)
jarsigner -verify release\mapsd3-1.0.0.aab
```

Ожидаемые значения для `1.0.0`:

- `package: name='com.mapsd3' versionCode='1' versionName='1.0.0'`;
- `application-label:'mapsd3'`;
- `launchable-activity: name='com.mapsd3.MainActivity'`;
- `Verifies`, `Verified using v2 scheme: true`, `Verified using v3 scheme: true`;
- отпечаток сертификата SHA-256 — `5597bd7e…bddb39` (см. таблицу выше).

## Публикация GitHub Release

Release notes хранятся в репозитории: [`docs/releases/v1.0.0.md`](releases/v1.0.0.md).

```powershell
# из корня репозитория; gh должен быть авторизован (gh auth login)
git tag -a v1.0.0 -m "mapsd3 1.0.0"
git push origin main --tags

gh release create v1.0.0 `
  release\mapsd3-1.0.0.apk `
  release\mapsd3-1.0.0.aab `
  release\mapping-1.0.0.zip `
  release\SHA256SUMS.txt `
  --repo Exeshn1k/mapsd3 `
  --title "mapsd3 1.0.0 — первый релиз" `
  --notes-file docs\releases\v1.0.0.md `
  --latest
```

## Чек-лист следующего релиза

1. Поднять `versionCode` (на 1 больше) и `versionName` в `app/build.gradle.kts`.
2. Обновить `docs/releases/vX.Y.Z.md`, таблицу в этом файле и ссылки в `README.md`.
3. Прогнать `:core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease`.
4. Проверить APK через `zipalign`, `apksigner`, `aapt2`; проверить AAB через `jarsigner`.
5. Пересчитать `SHA256SUMS.txt`, создать тег и GitHub Release, приложить APK, AAB, mapping и суммы.
6. Убедиться, что GitHub Actions зелёный (CI собирает debug APK и проверяет unsigned release-сборку).
