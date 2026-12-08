<p align="center">
  <img src="assets/KLrestart-banner.png" alt="KLrestart" width="100%">
</p>

<p align="center">
  <a href="https://github.com/dsclaimerr/KLrestart/releases">
    <img src="https://img.shields.io/badge/Release-1.0.1-blue?style=flat" alt="Release 1.0.1">
  </a>
  <img src="https://img.shields.io/badge/Paper-1.21.11-blue?style=flat" alt="Paper 1.21.11">
  <img src="https://img.shields.io/badge/Purpur-1.21.11-blue?style=flat" alt="Purpur 1.21.11">
  <img src="https://img.shields.io/badge/Java-21-orange?style=flat" alt="Java 21">
  <img src="https://img.shields.io/badge/License-Apache_2.0-blue?style=flat" alt="License Apache 2.0">
</p>

<p align="center">
  <b><a href="#русский">Русский</a></b> · <b><a href="#english">English</a></b>
</p>

---

## Русский

KLrestart перезапускает сервер по расписанию. По умолчанию — в 03:00 и 12:00 по Москве.
Перед рестартом предупреждает игроков в чате, титле и звуком, потом выполняет `/restart`
от консоли.

Paper / Purpur 1.21.11, Java 21. Внешних зависимостей нет, jar весит около 60 КБ.

### Как это работает

Один повторяющийся таск раз в секунду сравнивает текущее время с ближайшим слотом — больше
в фоне ничего не крутится. Расписание считается через `java.time`, поэтому переход через
полночь и смена времени на машине не ломают отсчёт. Если сервер поднялся позже слота и
опоздание больше `grace-period-minutes`, слот пропускается, а не догоняется.

Слоты правятся прямо из игры и сразу пишутся в `config.yml`. Отменённые и отложенные слоты
переживают перезапуск сервера.

### Установка

1. Положить jar в `plugins/`.
2. Прописать в `spigot.yml` путь к стартовому скрипту:
   ```yaml
   settings:
     restart-script: ./start.sh
   ```
3. Запускать сервер скриптом с циклом — готовый лежит в [`samples/start.sh`](samples/start.sh):
   ```bash
   #!/bin/sh
   while true; do
     java -Xms4G -Xmx4G -jar purpur-1.21.11.jar nogui
     echo "Restart in 5 seconds. Ctrl+C to cancel."
     sleep 5
   done
   ```
   Не забыть `chmod +x start.sh`.
4. Для русских сообщений поставить `language: ru` в `config.yml`.

Шаги 2 и 3 обязательны. Без них и `restart`, и `spigot:restart` просто выключают сервер:
в консоли будет `Startup script './start.sh' does not exist! Stopping server.`

### Команды

`/klrestart`, алиас `/klr`.

| Команда | Что делает | Право |
|---|---|---|
| `/klr status` | ближайший слот, остаток, таймзона, состояние | `klrestart.status` |
| `/klr now [confirm]` | рестарт сейчас, со словом подтверждения | `klrestart.now` |
| `/klr cancel` | отменить ближайший слот | `klrestart.cancel` |
| `/klr resume` | вернуть отменённые слоты | `klrestart.cancel` |
| `/klr skip` | пропустить ближайший слот | `klrestart.cancel` |
| `/klr delay 10m` | отложить ближайший слот | `klrestart.delay` |
| `/klr schedule list` | список слотов | `klrestart.schedule` |
| `/klr schedule add 04:30` | добавить слот | `klrestart.schedule` |
| `/klr schedule remove 04:30` | удалить слот | `klrestart.schedule` |
| `/klr schedule toggle 04:30` | включить/выключить слот | `klrestart.schedule` |
| `/klr reload` | перечитать конфиги | `klrestart.reload` |
| `/klr test 5m` | показать, как выглядит оповещение | `klrestart.admin` |

`klrestart.status` и `klrestart.notify` есть у всех, остальные — у операторов.
`klrestart.admin` выдаёт всё сразу. Права проверяются на каждый вызов без кэша, поэтому
изменения в LuckPerms применяются сразу.

### Конфиг

Все ключи прокомментированы в самих файлах. Основное:

- `language` — `en` или `ru`.
- `time-zone`, `schedule` — таймзона и слоты (`time`, `enabled`, необязательные `weekdays` и свои `thresholds`).
- `thresholds` — пороги предупреждений: `30m`, `15m`, `10m`, `5m`, `1m`, `30s`, `10s`, `5s`…`1s`.
- `notifications.chat` — сообщения в чат.
- `notifications.title` — титл и сабтитл; `fade-in`, `stay`, `fade-out` в тиках. Дефолт 2/13/4 — весь титл укладывается в секунду, чтобы отсчёт не наслаивался сам на себя.
- `notifications.sound` — звук на каждом предупреждении: имя (`minecraft:block_note_block_pling`), `volume`, `pitch`. Отключается через `enabled: false`.
- `restart.pre-commands`, `restart.chain`, `restart.kick`, `skip-when-empty` — что и в каком порядке выполняется перед рестартом.
- `grace-period-minutes`, `delay-limit`, `confirm.timeout-seconds`, `debug`.

Тексты — в `messages.yml` (en) и `messages_ru.yml` (ru), формат MiniMessage. Значения
плейсхолдеров вставляются как текст, а не как разметка, так что через имя игрока или
аргумент команды нельзя подсунуть свои теги. Битое значение в конфиге не роняет плагин:
в лог уходит предупреждение, вместо значения берётся дефолт.

### Скриншоты

<p align="center">
  <img src="assets/chat_demo.png" alt="Предупреждение в чате" width="80%">
  <br>
  <img src="assets/title_demo.png" alt="Предупреждение в титле" width="70%">
  <br>
  <img src="assets/command_list_demo.png" alt="Список команд" width="45%">
</p>

### Для других плагинов

PlaceholderAPI подключается сам, если установлен: `%klrestart_next%`,
`%klrestart_next_remaining%`, `%klrestart_next_seconds%`, `%klrestart_status%`.

Есть `KLRestartApi` через `Bukkit.getServicesManager()` и три события:
`KLRestartWarningEvent`, `KLRestartPreRestartEvent` (отменяемое), `KLRestartCancelledEvent`.

### Сборка

Нужен JDK 21.

```bash
./gradlew build
```

Jar появится в `build/libs/`.

---

## English

KLrestart restarts the server on a schedule — 03:00 and 12:00 Europe/Moscow by default.
Players get chat, title and sound warnings, then the plugin runs `/restart` from the console.

Paper / Purpur 1.21.11, Java 21. No external dependencies, the jar is about 60 KB.

### How it works

A single repeating task runs once per second and compares the current time with the next
slot. Nothing else runs in the background. Slots are calculated with `java.time`, so
midnight crossovers and host clock changes don't break the countdown. If the server starts
after a slot and the delay exceeds `grace-period-minutes`, the slot is skipped instead of
being caught up.

Slots can be edited in game and are written straight to `config.yml`. Cancelled and delayed
slots survive a server restart.

### Installation

1. Drop the jar into `plugins/`.
2. Point `spigot.yml` at your start script:
   ```yaml
   settings:
     restart-script: ./start.sh
   ```
3. Run the server through a loop script — see [`samples/start.sh`](samples/start.sh):
   ```bash
   #!/bin/sh
   while true; do
     java -Xms4G -Xmx4G -jar purpur-1.21.11.jar nogui
     echo "Restart in 5 seconds. Ctrl+C to cancel."
     sleep 5
   done
   ```
   Run `chmod +x start.sh`.
4. Messages are English by default; `language: ru` switches to Russian.

Steps 2 and 3 are required. Without them both `restart` and `spigot:restart` only stop the
server, logging `Startup script './start.sh' does not exist! Stopping server.`

### Commands

`/klrestart`, alias `/klr`.

| Command | Description | Permission |
|---|---|---|
| `/klr status` | next slot, remaining time, zone, state | `klrestart.status` |
| `/klr now [confirm]` | restart now, with a confirmation word | `klrestart.now` |
| `/klr cancel` | cancel the next slot | `klrestart.cancel` |
| `/klr resume` | restore cancelled slots | `klrestart.cancel` |
| `/klr skip` | skip the next slot | `klrestart.cancel` |
| `/klr delay 10m` | postpone the next slot | `klrestart.delay` |
| `/klr schedule list` | list slots | `klrestart.schedule` |
| `/klr schedule add 04:30` | add a slot | `klrestart.schedule` |
| `/klr schedule remove 04:30` | remove a slot | `klrestart.schedule` |
| `/klr schedule toggle 04:30` | enable/disable a slot | `klrestart.schedule` |
| `/klr reload` | reload configs | `klrestart.reload` |
| `/klr test 5m` | preview a notification | `klrestart.admin` |

`klrestart.status` and `klrestart.notify` are granted to everyone, the rest to operators.
`klrestart.admin` grants everything. Permissions are checked on every call without caching,
so LuckPerms changes take effect immediately.

### Config

Every key is commented in the files themselves. The basics:

- `language` — `en` or `ru`.
- `time-zone`, `schedule` — zone and slots (`time`, `enabled`, optional `weekdays` and per-slot `thresholds`).
- `thresholds` — warning thresholds: `30m`, `15m`, `10m`, `5m`, `1m`, `30s`, `10s`, `5s`…`1s`.
- `notifications.chat` — chat messages.
- `notifications.title` — title and subtitle; `fade-in`, `stay`, `fade-out` are in ticks. Defaults 2/13/4 keep the whole title inside one second so the countdown doesn't overlap itself.
- `notifications.sound` — sound on every warning: name (`minecraft:block_note_block_pling`), `volume`, `pitch`. Set `enabled: false` to turn it off.
- `restart.pre-commands`, `restart.chain`, `restart.kick`, `skip-when-empty` — what runs before the restart and in which order.
- `grace-period-minutes`, `delay-limit`, `confirm.timeout-seconds`, `debug`.

Texts live in `messages.yml` (en) and `messages_ru.yml` (ru), MiniMessage format. Placeholder
values are inserted as plain text, not markup, so a player name or a command argument can't
inject tags. An invalid config value never crashes the plugin: it logs a warning and falls
back to the default.

### Screenshots

<p align="center">
  <img src="assets/chat_demo.png" alt="Chat warning" width="80%">
  <br>
  <img src="assets/title_demo.png" alt="Title warning" width="70%">
  <br>
  <img src="assets/command_list_demo.png" alt="Command list" width="45%">
</p>

### For other plugins

PlaceholderAPI is hooked automatically when present: `%klrestart_next%`,
`%klrestart_next_remaining%`, `%klrestart_next_seconds%`, `%klrestart_status%`.

There is `KLRestartApi` via `Bukkit.getServicesManager()` and three events:
`KLRestartWarningEvent`, `KLRestartPreRestartEvent` (cancellable), `KLRestartCancelledEvent`.

### Building

JDK 21 required.

```bash
./gradlew build
```

The jar lands in `build/libs/`.

---

Made for KOTLAND. [Discord](https://discord.gg/VPJNJWx2tW) · Apache License 2.0
