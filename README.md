# Фоторамка для Android TV

Бесплатный показ фотографий на телевизоре без лимита на их число: как приложение и как системная заставка.
Фотографии хранятся на телевизоре, поэтому показ работает и без интернета.

**[Скачать APK](https://github.com/alexEROLL/photoframe-tv/raw/main/tv.apk)** (Android TV 9 и новее)

## Установка через Downloader
1. Разрешите Downloader установку из неизвестных источников.
2. Введите адрес `github.com/alexEROLL/photoframe-tv/raw/main/tv.apk`.
3. Нажмите «Установить».

## Откуда берутся фото
- **С телефона по Wi‑Fi:** отсканируйте QR-код на экране и выберите снимки.
- **Из Google Фото:** отсканируйте QR-код, войдите в Google на телефоне и отметьте снимки. Нужны включённый Google Photos Picker API и OAuth-клиент типа Web application с redirect URI `https://alexeroll.github.io/photoframe-tv/`. Его Client ID вписывается в `docs/index.html`.

## Группы
Фото раскладываются по группам («Семья», «Отпуск» и другие). В меню «Группы» выбирается, какие из них показывать.

## Заставка
Кнопка «Сделать заставкой телевизора» открывает системные настройки. Если там нет «Фоторамки», выполните через ADB:

    settings put secure screensaver_components app.photoframe.tv65/app.photoframe.tv.PhotoDream

## Сборка
Нужны JDK 17+, Gradle 8.9+ и Android SDK 35: `gradle testReleaseUnitTest assembleRelease`.
Для подписи положите в корень `keystore.properties` и файл ключа. В репозиторий они не попадают.
