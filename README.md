<p align="center">
  <img src="assets/KLrestart-banner.png" alt="KLrestart" width="100%">
</p>

<p align="center">
  <a href="https://github.com/dsclaimerr/KLrestart/releases"><img src="https://img.shields.io/badge/Release-1.0.0-blue.svg" alt="Release 1.0.0"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache_2.0-blue.svg" alt="License: Apache 2.0"></a>
  <a href="https://papermc.io"><img src="https://img.shields.io/badge/Paper-1.21.11-blue.svg" alt="Paper 1.21.11"></a>
  <a href="https://purpurmc.org"><img src="https://img.shields.io/badge/Purpur-1.21.11-blue.svg" alt="Purpur 1.21.11"></a>
  <a href="https://discord.gg/VPJNJWx2tW"><img src="https://img.shields.io/badge/Discord-Server-5865F2.svg?logo=discord" alt="Discord"></a>
</p>

<p align="center">
  <b><a href="#-русский">🇷🇺 Русский</a></b> · <b><a href="#-english">🇬🇧 English</a></b>
</p>

---

## 🇷🇺 Русский

**KLrestart** — лёгкий и высокопроизводительный плагин автоматического рестарта для серверов Paper / Purpur **1.21.11**.

### 📖 Возможности

- **Высокая производительность** — один повторяющийся таск раз в 20 тиков с простыми `O(1)` сравнениями. Никаких тяжёлых циклов по игрокам и I/O на главном потоке.
- **Надёжный планировщик** — расчёт слотов на `java.time`, устойчивый к переходам через полночь и сдвигам времени. Учёт `grace-period` при старте сервера.
- **Чистые уведомления** — поддержка Чат, Title/Subtitle и звуковых оповещений. Настраиваемые пороги предупреждений и полная поддержка MiniMessage.
- **Гибкая цепочка рестарта** — pre-команды (`save-all`) ➔ опциональный кик ➔ цепочка команд (`restart` ➔ `spigot:restart` ➔ `Bukkit.shutdown()`).
- **Интеграции** — напрямую разрешения LuckPerms и опциональное расширение PlaceholderAPI (`%klrestart_next%`, `%klrestart_next_remaining%`, `%klrestart_next_seconds%`, `%klrestart_status%`).
- **Публичный API для разработчиков** — доступ через `Bukkit.getServicesManager()` (`KLRestartApi`) + 3 кастомных Bukkit-события (`KLRestartPreRestartEvent`, `KLRestartWarningEvent`, `KLRestartCancelledEvent`).

### ⚙️ Настройка рестарта

Для того чтобы сервер действительно **перезагружался**, а не просто выключался, необходимо:

1. В файле `spigot.yml` установить путь к вашему стартовому скрипту:
   ```yaml
   settings:
     restart-script: ./start.sh
   ```
2. Использовать зацикленный скрипт запуска (см. [samples/start.sh](samples/start.sh)):
   ```bash
   while true; do
       java -jar paper.jar nogui
       echo "Перезапуск через 5 секунд..."
       sleep 5
   done
   ```
   Без этого команды `restart` и `spigot:restart` просто остановят сервер.

### 🖼 Скриншоты

<p align="center">
  <img src="assets/chat_demo.png" alt="Предупреждение в чате" width="80%">
  <br><em>Предупреждение в чате</em>
</p>

<p align="center">
  <img src="assets/title_demo.png" alt="Предупреждение в титле" width="70%">
  <br><em>Предупреждение в титле</em>
</p>

<p align="center">
  <img src="assets/command_list_demo.png" alt="Список команд" width="45%">
  <br><em>Список команд</em>
</p>

### ⌨️ Команды и разрешения

- `/klrestart status` (`klrestart.status`) — посмотреть статус следующего запланированного рестарта.
- `/klrestart now [confirm]` (`klrestart.now`) — немедленный ручной рестарт (с опциональным словом подтверждения).
- `/klrestart cancel | resume | skip` (`klrestart.cancel`) — отменить, возобновить или пропустить запланированный слот.
- `/klrestart delay <duration>` (`klrestart.delay`) — отложить следующий рестарт (например `10m`, `1h30m`).
- `/klrestart schedule list | add | remove | toggle` (`klrestart.schedule`) — управлять слотами расписания динамически.
- `/klrestart reload` (`klrestart.reload`) — перезагрузить конфигурацию.
- `/klrestart test <threshold>` (`klrestart.admin`) — предпросмотр шаблонов уведомлений.

### 📦 Установка и сборка

1. Скачайте `KLrestart-*.jar` со [страницы релизов](https://github.com/dsclaimerr/KLrestart/releases).
2. Положите jar в папку `plugins/` вашего сервера.
3. Перезапустите сервер.

Сборка из исходников:

```bash
./gradlew build
```

Собранный jar появится в `build/libs/`.

---

## 🇬🇧 English

**KLrestart** is a lightweight, high-performance automated restart plugin for Paper / Purpur **1.21.11** servers.

### 📖 Features

- **High Performance** — exactly one repeating task every 20 ticks doing simple `O(1)` long comparisons. Zero heavy player loops per tick or main-thread I/O.
- **Reliable Scheduler** — `java.time`-based slot calculator resilient to midnight crossovers and time shifts. Includes `grace-period` handling on server boot.
- **Clean Notifications** — non-intrusive Chat, Title/Subtitle, and Sound notifications. Customizable warning thresholds and full MiniMessage support.
- **Flexible Restart Chain** — pre-commands (`save-all`) ➔ optional kick ➔ command chain (`restart` ➔ `spigot:restart` ➔ `Bukkit.shutdown()`).
- **Integrations** — direct LuckPerms permission handling and optional PlaceholderAPI expansion (`%klrestart_next%`, `%klrestart_next_remaining%`, `%klrestart_next_seconds%`, `%klrestart_status%`).
- **Public Developer API** — accessible via `Bukkit.getServicesManager()` (`KLRestartApi`) + 3 custom Bukkit events (`KLRestartPreRestartEvent`, `KLRestartWarningEvent`, `KLRestartCancelledEvent`).

### ⚙️ Restart Configuration

To ensure the server actually **restarts** instead of just stopping:

1. Set the path to your startup script in `spigot.yml`:
   ```yaml
   settings:
     restart-script: ./start.sh
   ```
2. Use a looping startup script (see [samples/start.sh](samples/start.sh)):
   ```bash
   while true; do
       java -jar paper.jar nogui
       echo "Restarting in 5 seconds..."
       sleep 5
   done
   ```
   Without this, both `restart` and `spigot:restart` commands will only stop the server.

### 🖼 Screenshots

<p align="center">
  <img src="assets/chat_demo.png" alt="Chat warning" width="80%">
  <br><em>Chat warning</em>
</p>

<p align="center">
  <img src="assets/title_demo.png" alt="Title warning" width="70%">
  <br><em>Title warning</em>
</p>

<p align="center">
  <img src="assets/command_list_demo.png" alt="Command list" width="45%">
  <br><em>Command list</em>
</p>

### ⌨️ Commands & Permissions

- `/klrestart status` (`klrestart.status`) — view status of the next scheduled restart.
- `/klrestart now [confirm]` (`klrestart.now`) — immediate manual restart (with optional confirmation word).
- `/klrestart cancel | resume | skip` (`klrestart.cancel`) — cancel, resume, or skip the scheduled slot.
- `/klrestart delay <duration>` (`klrestart.delay`) — postpone the next restart (e.g. `10m`, `1h30m`).
- `/klrestart schedule list | add | remove | toggle` (`klrestart.schedule`) — manage schedule slots dynamically.
- `/klrestart reload` (`klrestart.reload`) — reload configuration files.
- `/klrestart test <threshold>` (`klrestart.admin`) — preview notification templates.

### 📦 Installation & Build

1. Download `KLrestart-*.jar` from the [Releases page](https://github.com/dsclaimerr/KLrestart/releases).
2. Place the jar into your server's `plugins/` folder.
3. Restart the server.

Building from source:

```bash
./gradlew build
```

The compiled jar is produced in `build/libs/`.

---

<p align="center">
  💬 Join our <a href="https://discord.gg/VPJNJWx2tW">Discord server</a>
</p>

© 2026 KOTLAND. Licensed under the [Apache License 2.0](LICENSE).
