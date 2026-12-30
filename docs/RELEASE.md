# Выпуск релиза mapsd3

Документ описывает, как собирается, подписывается и публикуется релиз приложения.

## Текущий релиз

| Параметр | Значение |
| --- | --- |
| Версия | `1.4.0` (`versionName = "1.4.0"`) — тестовая сборка |
| `versionCode` | `5` |
| `applicationId` / `namespace` | `com.mapsd3` |
| Тег | `v1.4.0` |
| GitHub Release | <https://github.com/Exeshn1k/mapsd3/releases/tag/v1.4.0> |
| Release notes | [`releases/v1.4.0.md`](releases/v1.4.0.md) |
| minSdk / targetSdk / compileSdk | 26 / 37 / 37.2 |
| Карты | OSS по умолчанию: MapLibre 13.9.0 + OpenStreetMap (MapTiler при `MAPTILER_API_KEY`); Yandex MapKit 4.45.0-full — legacy-fallback (`GEO_PROVIDER=yandex`) |
| R8 | `isMinifyEnabled = true`, `isShrinkResources = true` (keep-правила MapKit из AAR) |
| Подпись APK | APK Signature Scheme v2 + v3 (v1 отключён, т.к. minSdk 26) |
| Сертификат подписи | `CN=mapsd3, OU=Mobile, O=mapsd3, L=Moscow, C=RU` |
| SHA-1 сертификата | `2D:49:ED:E2:87:F4:03:E1:B0:E7:20:BF:12:C1:80:60:E4:4B:EA:CF` |
| SHA-256 сертификата | `5597bd7e7717c469f07a3ca49951b14d3712cc92b7e6429ba77feb8532bddb39` |
| Действителен до | 2054-05-17 |

### Ассеты релиза

| Файл | Размер | SHA-256 |
| --- | --- | --- |
| `mapsd3-1.4.0.apk` | 194 050 552 Б | `caeef497b93625262b77e3cb6315556a609998ece7da20b6db8178ff60cdb441` |
| `mapsd3-1.4.0.aab` | 84 643 961 Б | `b18f28c5ff561c1275cbb4071111d3452f478049e419d3566395ba0fadbfcddf` |
| `mapping-1.4.0.zip` | 3 771 918 Б | `dcd90bd46615a0b01dae278389cbdba933d479677788c208b1256299eeaf66dc` |
| `SHA256SUMS.txt` | — | содержит суммы трёх файлов выше |

`mapping-1.4.0.zip` — R8 mapping для расшифровки стектрейсов релизной сборки (не нужен для установки). APK universal содержит нативные библиотеки MapLibre (`libmaplibre.so`) и Yandex MapKit (`libmaps-mobile.so`) для `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`, поэтому весит ≈ 194 МБ; AAB — ≈ 84,6 МБ за счёт split по ABI. В 1.4.0 исправлены компас/атрибуция, навигация переведена на реальную геолокацию (`RouteTracker`), метро перерисовано в светлой классической схеме, вкладка «Транспорт» убрана, добавлены интерактивные остановки/маршруты/подсветка веток метро на карте.

> Если после финальной пересборки размеры или хеши изменились, обновите таблицу выше, `SHA256SUMS.txt` и [`releases/v1.4.0.md`](releases/v1.4.0.md).

## Ключ MapKit при сборке

Онлайн-карты включаются, только если в сборку передан API-ключ Yandex MapKit. Ключ **не хранится в репозитории**:

- `app/build.gradle.kts` читает `MAPKIT_API_KEY` из `local.properties` в корне проекта, иначе из переменной окружения `MAPKIT_API_KEY`, и пишет значение в `BuildConfig.MAPKIT_API_KEY`;
- `local.properties` исключён в `.gitignore` (как и `keystore.properties`, `*.jks`, `release/`), ключ не коммитится и не попадает в документацию;
- ключ должен быть выпущен для продукта MapKit SDK (Mobile SDK), статус Active; ограничения — package `com.mapsd3`, SHA-1 debug/release (таблица в [`YANDEX_MAPS.md`](YANDEX_MAPS.md#23-ограничения-ключа-package--sha-1));
- после смены ключа нужна пересборка — значение вшивается в `BuildConfig` при компиляции.

```properties
# local.properties (локально, не в git)
sdk.dir=D\:\\Android\\Sdk
MAPKIT_API_KEY=ваш_ключ_MapKit
```

```powershell
# или переменной окружения на время сборки
$env:MAPKIT_API_KEY = "ваш_ключ_MapKit"
```

**В OSS-режиме (по умолчанию)** ключи не обязательны: `GEO_PROVIDER=oss`, MapLibre + OSM raster, Photon/Valhalla с fallback на Nominatim/OSRM (публичные demo); опционально `MAPTILER_API_KEY` (тайлы/стиль), `GEO_BFF_URL` (свой BFF), `GEO_OTP_URL` (OTP2), `GTFS_FEED_URL`. `MAPKIT_API_KEY` нужен только для legacy-fallback (`GEO_PROVIDER=yandex`); в CI ключей нет — сборка и тесты идут в keyless/офлайн-режиме. Релизные APK/AAB 1.4.0 собраны локально с `MAPKIT_API_KEY` (fallback) и без `MAPTILER_API_KEY` (OSM raster).

## Ключ подписи

Релиз подписан ключом `mapsd3` (RSA 4096, alias `mapsd3`). **Keystore и пароли не хранятся в репозитории** и не должны туда попадать:

- `.gitignore` исключает `keystore.properties`, `*.jks`, `*.keystore`, `*.p12`, `release/`, `local.properties`;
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

# MAPKIT_API_KEY — в local.properties или в $env:MAPKIT_API_KEY; без него соберётся офлайн-вариант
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
Copy-Item app\build\outputs\apk\release\app-release.apk    "$rel\mapsd3-1.1.0.apk" -Force
Copy-Item app\build\outputs\bundle\release\app-release.aab "$rel\mapsd3-1.1.0.aab" -Force
Compress-Archive app\build\outputs\mapping\release\mapping.txt "$rel\mapping-1.1.0.zip" -Force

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
$apk = "release\mapsd3-1.1.0.apk"

# выравнивание и подпись (должны быть v2: true и v3: true, v1: false)
& "$bt\zipalign.exe" -c -P 16 -v 4 $apk | Select-Object -Last 2
& "$bt\apksigner.bat" verify --verbose --print-certs $apk

# пакет, версия, название, точка входа и ABI
& "$bt\aapt2.exe" dump badging $apk | Select-String "^package:|^application-label:|^launchable-activity:|^native-code:"

# AAB подписан тем же ключом (jarsigner завершится с "jar verified")
jarsigner -verify release\mapsd3-1.1.0.aab
```

Ожидаемые значения для `1.1.0`:

- `package: name='com.mapsd3' versionCode='2' versionName='1.1.0'`;
- `targetSdkVersion:'37'`;
- `native-code: 'arm64-v8a' 'armeabi-v7a' 'x86' 'x86_64'`;
- `application-label:'mapsd3'`;
- `launchable-activity: name='com.mapsd3.MainActivity'`;
- `Verifies`, `Verified using v2 scheme: true`, `Verified using v3 scheme: true`, v1: `false`;
- отпечаток сертификата SHA-256 — `5597bd7e…bddb39` (см. таблицу выше);
- `jar verified` для AAB;
- 50 JVM-тестов (`:core:test` — 11, `:app:testDebugUnitTest` — 39) без падений.

## Публикация GitHub Release

Release notes хранятся в репозитории: [`docs/releases/v1.1.0.md`](releases/v1.1.0.md).

```powershell
# из корня репозитория; gh должен быть авторизован (gh auth login)
git tag -a v1.1.0 -m "mapsd3 1.1.0 — онлайн-карты Яндекса"
git push origin main --tags

gh release create v1.1.0 `
  release\mapsd3-1.1.0.apk `
  release\mapsd3-1.1.0.aab `
  release\mapping-1.1.0.zip `
  release\SHA256SUMS.txt `
  --repo Exeshn1k/mapsd3 `
  --title "mapsd3 1.1.0 — онлайн-карты Яндекса" `
  --notes-file docs\releases\v1.1.0.md `
  --latest
```

## История релизов

| Версия | `versionCode` | Дата | Ассеты (размер / SHA-256) | Notes |
| --- | --- | --- | --- | --- |
| `1.1.0` | 2 | 30.12.2026 | `mapsd3-1.1.0.apk` 143 399 314 Б / `1d3e44af…4075cf8`; `mapsd3-1.1.0.aab` 65 807 742 Б / `87b32fee…4899c2b4`; `mapping-1.1.0.zip` 3 348 638 Б / `d118314f…0f5d47ef9` | [`releases/v1.1.0.md`](releases/v1.1.0.md) |
| `1.0.0` | 1 | 30.12.2026 | `mapsd3-1.0.0.apk` 1 659 953 Б / `56cbf1d8f80ff4264cabfcac6cd1736feb2ba6dd6d8b6f251ec48ca0faf54a04`; `mapsd3-1.0.0.aab` 4 261 380 Б / `f0fc2c9ead3b99d0268e9186d9912d83b49a125b18c77e4d21caea5b3e080486`; `mapping-1.0.0.zip` 2 749 134 Б / `f9de900d2602d9399aa03221049020b3f66b0070b4f2abcb45d1e54b38ec5ef9` | [`releases/v1.0.0.md`](releases/v1.0.0.md) |

## Чек-лист следующего релиза

1. Поднять `versionCode` (на 1 больше) и `versionName` в `app/build.gradle.kts`.
2. Обновить `docs/releases/vX.Y.Z.md`, таблицу в этом файле, историю релизов и ссылки в `README.md`.
3. Проверить ключ MapKit: `MAPKIT_API_KEY` в локальном `local.properties` (не в git), ключ активен, ограничения package/SHA-1 актуальны; для онлайн-режима — ключ в сборке.
4. Прогнать `:core:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease`; проверить онлайн-режим на устройстве по чек-листу [`TESTING.md`](TESTING.md#8-проверка-онлайн-режима-yandex-mapkit).
5. Проверить APK через `zipalign`, `apksigner`, `aapt2`; проверить AAB через `jarsigner`; убедиться, что keep-правила MapKit попали в `mapping/release/configuration.txt`.
6. Пересчитать `SHA256SUMS.txt`, создать тег и GitHub Release, приложить APK, AAB, mapping и суммы; убедиться, что ключ и keystore не попали в коммит.
7. Убедиться, что GitHub Actions зелёный (CI без ключа собирает офлайн-вариант: тесты, debug APK и проверку unsigned release-сборки).
