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

**KLrestart** — лёгкий, высокопроизводительный и production-ready плагин автоматического рестарта для серверов Paper / Purpur **1.21.11**.

---

## 🇷🇺 Русский

### Основные возможности

- **Высокая производительность** — один повторяющийся таск раз в 20 тиков с простыми `O(1)` сравнениями. Никаких тяжёлых циклов по игрокам и I/O на главном потоке.
- **Надёжный планировщик** — расчёт слотов на `java.time`, устойчивый к переходам через полночь и сдвигам времени. Учёт `grace-period` при старте сервера.
- **Чистые уведомления** — только Чат и Title/Subtitle (без actionbar/bossbar/звуков). Настраиваемые пороги предупреждений и полная поддержка MiniMessage.

<p align="center">
  <img src="assets/chat_demo.png" alt="Предупреждение в чате" width="80%">
  <br>
  <em>Предупреждение в чате</em>
</p>

<p align="center">
  <img src="assets/title_demo.png" alt="Предупреждение в титле" width="70%">
  <br>
  <em>Предупреждение в титле</em>
</p>

- **Гибкая цепочка рестарта** — pre-команды (`save-all`) ➔ опциональный кик ➔ цепочка команд (`restart` ➔ `spigot:restart` ➔ `Bukkit.shutdown()`).
- **Интеграции** — напрямую разрешения LuckPerms и опциональное расширение PlaceholderAPI (`%klrestart_next%`, `%klrestart_next_remaining%`, `%klrestart_next_seconds%`, `%klrestart_status%`).
- **Публичный API для разработчиков** — доступ через `Bukkit.getServicesManager()` (`KLRestartApi`) + 3 кастомных Bukkit-события (`KLRestartPreRestartEvent`, `KLRestartWarningEvent`, `KLRestartCancelledEvent`).

### Команды и разрешения

- `/klrestart status` (`klrestart.status`) — посмотреть статус следующего запланированного рестарта.
- `/klrestart now [confirm]` (`klrestart.now`) — немедленный ручной рестарт (с опциональным словом подтверждения).
- `/klrestart cancel | resume | skip` (`klrestart.cancel`) — отменить, возобновить или пропустить запланированный слот.
- `/klrestart delay <duration>` (`klrestart.delay`) — отложить следующий рестарт (например `10m`, `1h30m`).
- `/klrestart schedule list | add | remove | toggle` (`klrestart.schedule`) — управлять слотами расписания динамически.
- `/klrestart reload` (`klrestart.reload`) — перезагрузить конфигурацию.
- `/klrestart test <threshold>` (`klrestart.admin`) — предпросмотр шаблонов уведомлений.

<p align="center">
  <img src="assets/command_list_demo.png" alt="Список команд" width="45%">
  <br>
  <em>Список команд</em>
</p>

---

## 🇬🇧 English

### Key Features

- **High Performance** — exactly one repeating task every 20 ticks doing simple `O(1)` long comparisons. Zero heavy player loops per tick or main-thread I/O.
- **Reliable Scheduler** — `java.time`-based slot calculator resilient to midnight crossovers and time shifts. Includes `grace-period` handling on server boot.
- **Clean Notifications** — non-intrusive Chat and Title/Subtitle notifications only (no actionbar/bossbar/sounds). Customizable warning thresholds and full MiniMessage support.
- **Flexible Restart Chain** — pre-commands (`save-all`) ➔ optional kick ➔ command chain (`restart` ➔ `spigot:restart` ➔ `Bukkit.shutdown()`).
- **Integrations** — direct LuckPerms permission handling and optional PlaceholderAPI expansion.
- **Public Developer API** — accessible via `Bukkit.getServicesManager()` (`KLRestartApi`) + 3 custom Bukkit events.

### Commands & Permissions

- `/klrestart status` (`klrestart.status`) — view status of the next scheduled restart.
- `/klrestart now [confirm]` (`klrestart.now`) — immediate manual restart (with optional confirmation word).
- `/klrestart cancel | resume | skip` (`klrestart.cancel`) — cancel, resume, or skip the scheduled slot.
- `/klrestart delay <duration>` (`klrestart.delay`) — postpone the next restart (e.g. `10m`, `1h30m`).
- `/klrestart schedule list | add | remove | toggle` (`klrestart.schedule`) — manage schedule slots dynamically.
- `/klrestart reload` (`klrestart.reload`) — reload configuration files.
- `/klrestart test <threshold>` (`klrestart.admin`) — preview notification templates.

---

## 📦 Загрузка / Download

Готовые сборки доступны на [странице релизов](https://github.com/dsclaimerr/KLrestart/releases) — скачайте `KLrestart-*.jar` и положите в папку `plugins/` вашего сервера.

## 🛠 Сборка из исходников / Building from Source

```bash
./gradlew build
```

Собранный jar появится в `build/libs/`.

---

<p align="center">
  💬 Присоединяйтесь к нашему <a href="https://discord.gg/VPJNJWx2tW">Discord-серверу проекта</a>
</p>

© 2026 KOTLAND. Licensed under the [Apache License 2.0](LICENSE).
