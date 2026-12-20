<img src="fastlane/metadata/android/en-US/images/icon.png" width="74" alt="!">

# Game of Incidents для Android

[English](README.en.md) · [Платформа](https://game.sresh.ru) · [Исходники сервера](https://github.com/fadeinflames/game-of-incidents)

[![Android CI](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml/badge.svg)](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml) [![Android 8+](https://img.shields.io/badge/Android-8%2B-356344)](app/build.gradle.kts) [![Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

Тренажёр инцидентов в живых Linux- и Kubernetes-окружениях. Найдите кейс, откройте терминал, проверьте гипотезу и отправьте решение на проверку. С того же аккаунта можно продолжить попытку в браузере.

<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="30%" alt="GOI"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="30%" alt="Nginx · 502"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="30%" alt="TTY">

- Каталог с поиском, фильтрами и избранным. Тренировка с руководством или самостоятельное расследование.
- Три оболочки, Ctrl и Alt, редактор команд, подтверждение вставки, отдельная панель задания и Grafana на поддерживаемых серверах.
- История, подсказки со штрафом, оценка и разбор. Русский и английский интерфейс. Текст заданий приходит с сервера.
- Системная, светлая, тёмная и AMOLED-темы. Сервисы Google Play не нужны.

## Установка

[Скачать APK 0.1.0-beta.1](https://github.com/fadeinflames/game-of-incidents-android/releases/download/v0.1.0-beta.1/game-of-incidents.apk) · [SHA-256](https://github.com/fadeinflames/game-of-incidents-android/releases/download/v0.1.0-beta.1/game-of-incidents.apk.sha256) · [Описание выпуска](https://github.com/fadeinflames/game-of-incidents-android/releases/tag/v0.1.0-beta.1)

Это предварительная версия для Android 8+. Выберите APK в загрузках и разрешите установку из этого источника, если Android запросит подтверждение. После установки можно снова запретить установку из этого источника. Приложение использует постоянный сертификат проекта. У тестовых сборок до публикации другая подпись.

**Для сборки из исходников** нужны JDK 17, Android SDK 36, Build Tools 35.0.0, Node.js и npm.

```sh
./gradlew clean lintDebug testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

В Windows используйте `gradlew.bat`. [Подробности сборки](docs/build.md). На iPhone и iPad откройте в Safari [инструкцию](https://game.sresh.ru/install) или путь `/install` своего обновлённого сервера. См. инструкции Apple для [iPhone](https://support.apple.com/ru-ru/guide/iphone/iphea86e5236/ios) и [iPad](https://support.apple.com/ru-ru/guide/ipad/ipad8f1f7a29/ipados).

## Подключение

При первом запуске проверьте адрес. Официальный вариант — `https://game.sresh.ru`. Для своего сервера укажите HTTPS-адрес без пути или выберите изображение QR с этим адресом. Нужен [API v1](docs/api-self-hosted.md). До обновления сервера приложение может сообщить о несовместимости. В профиле можно переключать серверы. Время на стенде продолжает идти, даже когда телефон заблокирован.

## Обновления

В Obtainium добавьте GitHub-репозиторий `https://github.com/fadeinflames/game-of-incidents-android` и включите предварительные выпуски. В профиле GOI выберите внешний менеджер обновлений. Встроенная проверка обращается к стабильному каналу. Стабильных выпусков пока нет, репозиторий F-Droid и заявка в каталог не опубликованы.

[![Release](https://img.shields.io/github/v/release/fadeinflames/game-of-incidents-android?include_prereleases)](https://github.com/fadeinflames/game-of-incidents-android/releases) [![Downloads](https://img.shields.io/github/downloads/fadeinflames/game-of-incidents-android/total)](https://github.com/fadeinflames/game-of-incidents-android/releases)

[![Add to Obtainium](https://img.shields.io/badge/Add_to-Obtainium-304e76)](obtainium://add/https%3A%2F%2Fgithub.com%2Ffadeinflames%2Fgame-of-incidents-android)

[Установка и обновления](docs/distribution.md) · [Конфиденциальность](PRIVACY.md) · [Безопасность](SECURITY.md) · [Лицензия Apache-2.0](LICENSE)
