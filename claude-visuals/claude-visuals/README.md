# Claude Visuals (Fabric, Minecraft 1.21.11, Java 21)

Клиентский визуальный мод. **Right Shift** открывает и закрывает меню.

## Функции
- Меню на Right Shift (переключатели, настройки сохраняются в `config/claudevisuals.json`)
- HUD: watermark, FPS, координаты, направление, часы
- Rainbow-режим для HUD
- Fullbright (клиентский ночной эффект, на сервер ничего не отправляет)
- Zoom: держи `C`

## Сборка (нужен JDK 21)
```
./gradlew build        # Windows: gradlew.bat build
```
Готовый jar: `build/libs/claude-visuals-1.0.0.jar`

Запуск из IDE: `./gradlew runClient`

## Установка
Fabric Loader 0.18.1+, Fabric API 0.139.5+1.21.11 (или новее для 1.21.11), положить jar в папку `mods`.

## Если gradle ругается на версии
Актуальные версии смотри на https://fabricmc.net/develop/ и правь `gradle.properties`.
