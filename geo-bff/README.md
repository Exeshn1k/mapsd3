# mapsd3 geo-bff

Нулевой по зависимостям reference-BFF для OSS-слоя карт mapsd3 (Node 18+). Проксирует и нормализует ответы открытых сервисов в контракт `docs/GEO_OSS_MIGRATION.md §5`.

## Запуск

```powershell
cd geo-bff
$env:PORT = "8787"
# опционально: свои инстансы вместо публичных demo
$env:GEO_PHOTON_URL = "http://localhost:2322"
$env:GEO_VALHALLA_URL = "http://localhost:8002"
$env:GEO_OTP_URL = "http://localhost:8080/otp"   # OTP2 GraphQL: /otp/gtfs/v1
$env:MAPTILER_API_KEY = "..."                      # не логируется
node server.mjs
```

Проверка: `curl http://127.0.0.1:8787/healthz`.

## Маршруты

| Метод | Путь | Назначение |
| --- | --- | --- |
| GET | `/healthz` | статус и какие провайдеры настроены |
| GET | `/api/geo/search?q=&limit=&lat=&lon=` | Photon → Nominatim fallback |
| GET | `/api/geo/reverse?lat=&lon=` | Photon → Nominatim fallback |
| POST | `/api/geo/route` | Valhalla → OSRM fallback (`mode`: car/bike/foot) |
| POST | `/api/geo/transit` | OTP2 GraphQL; без `GEO_OTP_URL` — `503 {"error":"otp_unavailable","fallback":"schedule","degraded":true}` |
| GET | `/api/geo/style` | MapLibre style JSON (OSM raster, attribution `© OpenStreetMap contributors`) |

## Env

`PORT`, `GEO_PHOTON_URL`, `GEO_NOMINATIM_URL`, `GEO_VALHALLA_URL`, `GEO_OSRM_URL`, `GEO_OSRM_FOOT_URL`, `GEO_OSRM_BIKE_URL`, `GEO_OTP_URL`, `OSM_TILE_URL`, `MAPTILER_API_KEY`.

Публичные demo-серверы Photon/Valhalla/Nominatim/OSRM не дают SLA и не предназначены для высокой нагрузки: для продакшена поднимите собственные инстансы или используйте платный tile-провайдер с ключом `MAPTILER_API_KEY`. Ключи не логируются.
