# Weather — Агрегированный прогноз осадков

Android-приложение (Kotlin, Jetpack Compose, Material 3) для получения агрегированного прогноза осадков на ближайшие 24 часа с оценкой точности источников по локации.

## Стек

- **Платформа**: Android, minSdk 26, compileSdk/targetSdk 35
- **UI**: Jetpack Compose + Material 3 (динамические цвета), Glance (виджет)
- **DI**: Hilt
- **Сеть**: Retrofit + kotlinx.serialization
- **Хранилище**: Room (схема v2), DataStore Preferences
- **Фоновая работа**: WorkManager
- **Графики**: Compose Canvas

## Источники данных

1. **Open-Meteo** — прогноз, факт, геокодинг (без ключа)
2. **MET Norway** — compact-формат (без ключа)
3. **OpenWeatherMap** — 5 дней / 3 часа (опционально, ключ `openweathermap.key`)
4. **WeatherAPI.com** — опционально, ключ `weatherapi.key`

## Сборка

```bash
# Клонировать репозиторий
git clone <repo-url>
cd weather

# Настроить API ключи (опционально)
echo 'openweathermap.key=your_key' > app/local.properties
echo 'weatherapi.key=your_key' >> app/local.properties

# Собрать debug
./gradlew assembleDebug

# Собрать release
./gradlew assembleRelease
```

### Настройка подписи release

В `gradle.properties` (или через переменные окружения):

```properties
KEYSTORE_FILE=/path/to/keystore.jks
KEYSTORE_PASSWORD=your_password
KEY_ALIAS=your_alias
KEY_PASSWORD=your_key_password
```

## Структура проекта

```
app/src/main/java/ru/rufp/weather/
├── data/
│   ├── local/          # Room entities, DAOs, Database, DataStore
│   ├── network/        # Retrofit APIs, WeatherProvider interface, providers
│   ├── repository/     # ForecastRepository
│   ├── update/         # UpdateChecker, UpdateStorage
│   └── worker/         # SyncWorker, WeightsRecalcWorker, UpdateCheckWorker
├── di/                 # Hilt modules
├── domain/
│   ├── model/          # Доменные модели
│   └── util/           # WeightCalculator, PrecipitationAggregator,
│                       # PrecipIntervalDetector, HourlyInterpolator
├── ui/
│   ├── MainActivity.kt
│   ├── MainViewModel.kt
│   ├── NowScreen.kt
│   ├── SourcesScreen.kt
│   ├── AboutScreen.kt
│   ├── LocationDialog.kt
│   ├── Navigation.kt
│   ├── components/     # HourlyChartCanvas
│   └── widget/         # WeatherWidget, WeatherWidgetReceiver
└── WeatherApp.kt
```

## Основные функции

- Агрегация прогноза от 4 источников с взвешиванием по Brier score
- Оценка точности каждого источника (MAE, hit rate, CSI)
- Фоновая синхронизация каждые 30 минут (WorkManager)
- Виджет 4×1 на домашнем экране (Glance)
- Самообновление через GitHub Releases
- Полная автономность (кэш последнего прогноза)
- Приватность: без аналитики, координаты округляются

## Тесты

```bash
# Запуск юнит-тестов
./gradlew testDebugUnitTest

# Покрытие
./gradlew jacocoTestReport
```

Обязательные тесты: `AggregatorTest`, `MetricsTest`, `UpdateCheckerTest`, `HourlyInterpolatorTest`, `TimeParsersTest`, `PrecipMappersTest`, `PrecipIntervalDetectorTest`.

## Лицензия

MIT
