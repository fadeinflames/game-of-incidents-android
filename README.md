<img src="fastlane/metadata/android/en-US/images/icon.png" width="74" alt="!">

# Game of Incidents для Android

[English](README.en.md) · [Платформа](https://game.fadeinflames.xyz) · [Исходники сервера](https://github.com/fadeinflames/game-of-incidents)

[![Android CI](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml/badge.svg)](https://github.com/fadeinflames/game-of-incidents-android/actions/workflows/ci.yml) [![Android 8+](https://img.shields.io/badge/Android-8%2B-356344)](app/build.gradle.kts) [![Apache 2.0](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

Тренажёр инцидентов в живых Linux- и Kubernetes-окружениях. Найдите кейс, откройте терминал, проверьте гипотезу и отправьте решение на проверку. С того же аккаунта можно продолжить попытку в браузере.

<img src="docs/screenshots/connect.png" width="30%" alt="Выбор сервера"> <img src="docs/screenshots/catalog-dark.png" width="30%" alt="Каталог и разминка"> <img src="docs/screenshots/incident.png" width="30%" alt="Задание перед запуском">

Интерфейс beta.3 на эмуляторе Android 16. Каталог и задание показаны на тестовых данных.

- Поиск по выводу, заметки и отдельные черновики для каждой вкладки. Сравнение соседних проверок по критериям.
- На поддерживаемых серверах доступны короткие разминки по метрикам, коду, селекторам и SQL. Очередь повторения общая с веб-версией.
- Каталог с поиском, фильтрами и избранным. Тренировка с руководством или самостоятельное расследование.
- Три оболочки, Ctrl и Alt, редактор команд, подтверждение вставки, отдельная панель задания и Grafana на поддерживаемых серверах.
- История, подсказки со штрафом, оценка и разбор. Русский и английский интерфейс. Текст заданий приходит с сервера.
- Системная, светлая, тёмная и AMOLED-темы. Сервисы Google Play не нужны.

## Установка

[Скачать APK 0.1.0-beta.3](https://github.com/fadeinflames/game-of-incidents-android/releases/download/v0.1.0-beta.3/game-of-incidents.apk) · [SHA-256](https://github.com/fadeinflames/game-of-incidents-android/releases/download/v0.1.0-beta.3/game-of-incidents.apk.sha256) · [Описание выпуска](https://github.com/fadeinflames/game-of-incidents-android/releases/tag/v0.1.0-beta.3)

[![Add to Obtainium (beta)](https://img.shields.io/badge/Add_to_Obtainium-beta-304e76)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22ru.sresh.gameofincidents%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Ffadeinflames%2Fgame-of-incidents-android%22%2C%22author%22%3A%22fadeinflames%22%2C%22name%22%3A%22Game%20of%20Incidents%22%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Atrue%7D%22%7D) · [Как установить через Obtainium](#обновления)

Это предварительная версия для Android 8+. Выберите APK в загрузках и разрешите установку из этого источника, если Android запросит подтверждение. После установки можно снова запретить установку из этого источника. Приложение использует постоянный сертификат проекта. У тестовых сборок до публикации другая подпись.

**Для сборки из исходников** нужны JDK 17, Android SDK 36, Build Tools 35.0.0, Node.js и npm.

```sh
./gradlew clean lintDebug testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

В Windows используйте `gradlew.bat`. [Подробности сборки](docs/build.md). На iPhone и iPad откройте в Safari [инструкцию](https://game.fadeinflames.xyz/install) или путь `/install` своего обновлённого сервера. См. инструкции Apple для [iPhone](https://support.apple.com/ru-ru/guide/iphone/iphea86e5236/ios) и [iPad](https://support.apple.com/ru-ru/guide/ipad/ipad8f1f7a29/ipados).

## Подключение

Нажмите «Подключиться». Начиная с beta.3 приложение автоматически заменяет старый официальный адрес на `https://game.fadeinflames.xyz`. После смены адреса войдите заново.

Для своей установки выберите «Другой сервер или QR-код» и укажите HTTPS-адрес без пути или выберите изображение QR. Сохранённые адреса своих серверов останутся в списке. Нужен [API v1](docs/api-self-hosted.md). Время на стенде продолжает идти, даже когда телефон заблокирован.

## Обновления

На телефоне нажмите кнопку **Add to Obtainium** выше и подтвердите импорт. Откройте Game of Incidents в списке Obtainium и потяните экран вниз. Появятся версия и кнопка установки.

Чтобы добавить вручную, вставьте `https://github.com/fadeinflames/game-of-incidents-android` в «Добавить приложение». В разделе «Параметры выпуска» включите **«Включать предварительные выпуски»** до нажатия «Добавить». Если источник уже есть, включите этот параметр в его настройках и обновите карточку. Пока опубликована только бета, без этой настройки Obtainium не найдёт выпуск.

В профиле GOI выберите внешний менеджер обновлений. Встроенная проверка ищет только стабильные версии. Репозиторий F-Droid и заявка в каталог пока не опубликованы.

[![Release](https://img.shields.io/github/v/release/fadeinflames/game-of-incidents-android?include_prereleases)](https://github.com/fadeinflames/game-of-incidents-android/releases) [![Downloads](https://img.shields.io/github/downloads/fadeinflames/game-of-incidents-android/total)](https://github.com/fadeinflames/game-of-incidents-android/releases)

[Установка и обновления](docs/distribution.md) · [Конфиденциальность](PRIVACY.md) · [Безопасность](SECURITY.md) · [Лицензия Apache-2.0](LICENSE)
