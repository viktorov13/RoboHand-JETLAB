# robot-hand-controller

Минимальный сервер управления робо-рукой (21 сервопривод) через WebSocket + COM-порт.

## Что делает

- Принимает управление по WebSocket (`/ws`).
- Разрешает только одного активного WebSocket-клиента.
- Принимает `move`-команды строго на 21 сервопривод.
- Добавляет безопасный тайминг `5000 ms` на команду (один `T5000` в конце строки в режиме `single-t`).
- Формирует и отправляет строку команды в COM-порт.
- По умолчанию отправляет одну полную строку на все 21 сервопривод (без батчей).
- При необходимости можно включить пакетный режим через `COMMAND_BATCH_SIZE`.
- Если приходит новый `move` во время выполнения прошлого движения: сервер сначала отправляет `STOP` (короткий burst), потом новую команду.
- `stop` всегда доступен и отправляет `STOP` коротким burst.
- Фонового спама `STOP` нет: команды отправляются только по `move/stop/idle`.
- Если 30 секунд нет подключений: запускает `idle`-последовательность по пальцам
  (`pinky -> ring -> middle -> index -> thumb`), по 5 секунд на палец.

## Протокол WebSocket

### 1) Move (объект)

```json
{
  "type": "move",
  "servos": [
    { "id": 1, "signal": 950 },
    { "id": 2, "signal": 600 },
    { "id": 3, "signal": 1200 },
    { "id": 4, "signal": 1100 },
    { "id": 5, "signal": 1100 },
    { "id": 6, "signal": 1100 },
    { "id": 7, "signal": 1200 },
    { "id": 8, "signal": 1500 },
    { "id": 9, "signal": 700 },
    { "id": 10, "signal": 1400 },
    { "id": 11, "signal": 1900 },
    { "id": 12, "signal": 1000 },
    { "id": 13, "signal": 1000 },
    { "id": 14, "signal": 1500 },
    { "id": 15, "signal": 1900 },
    { "id": 16, "signal": 1000 },
    { "id": 17, "signal": 2000 },
    { "id": 18, "signal": 2000 },
    { "id": 19, "signal": 500 },
    { "id": 20, "signal": 1900 },
    { "id": 21, "signal": 1500 }
  ]
}
```

### 2) Move (массив без обёртки)

```json
[
  { "id": 1, "signal": 700 },
  { "id": 2, "signal": 600 }
]
```

Важно: в продакшене массив должен содержать ровно 21 элемент.

### 2.1) Move Partial (для точечного теста одного/нескольких каналов)

```json
{
  "type": "move_partial",
  "servos": [
    { "id": 5, "signal": 2100 }
  ]
}
```

### Диапазоны сигналов по сервоприводам

Сервер валидирует сигналы по индивидуальным диапазонам (из файла `Диапазоны_вращения_сервоприводов.xlsx`):

- `S1: 600..950`, `S2: 600..1700`, `S3: 1200..2000`, `S4: 1100..1900`, `S5: 1100..2100`
- `S6: 1100..2300`, `S7: 1200..1700`, `S8: 1500..2400`, `S9: 700..1900`, `S10: 500..2300`
- `S11: 1000..1900`, `S12: 1000..2000`, `S13: 1000..2300`, `S14: 1000..2000`, `S15: 1200..1900`
- `S16: 1000..2200`, `S17: 800..2000`, `S18: 1100..2000`, `S19: 500..1000`, `S20: 1000..1900`
- `S21: 700..1500`

### 3) Stop

```json
{ "type": "stop" }
```

или

```json
{ "command": "stop" }
```

Примечание: `stop` отменяет текущее движение, а следующий `move` стартует как новая команда.

## Формат COM-команды

`COMMAND_MODE=single-t` (по умолчанию, рекомендуемый режим для вашей платы):

```text
#1P<s1>#2P<s2>...#21P<s21>T5000\r\n
```

`COMMAND_MODE=per-servo-t`:

```text
#1P<s1>T5000#2P<s2>T5000...#21P<s21>T5000\r\n
```

## Конфигурация (env)

- `LISTEN_ADDR` (default `:8081`)
- `WS_PATH` (default `/ws`)
- `SERIAL_PORT` (обязательно, если `DRY_RUN=false`)
- `SERIAL_BAUD` (default `9600`)
- `DRY_RUN` (`true/false`, default `false`)
- `COMMAND_MODE` (`single-t` или `per-servo-t`, default `single-t`)
- `SAFE_MOVE_MS` (default `5000`)
- `IDLE_WAIT_SECONDS` (default `30`)
- `IDLE_STEP_MS` (default `5000`)
- `IDLE_POSE_PATH` (default `config/idle_pose.json`)
- `WS_READ_LIMIT_BYTES` (default `1048576`)
- `COMMAND_BATCH_SIZE` (default `0`, `0` = без батчей/одна полная строка)
- `COMMAND_BATCH_DELAY_MS` (default `50`)

## idle-поза

Файл: `config/idle_pose.json`.

Там теперь выставлена `relaxed idle`-поза (без упора в крайние значения, чтобы снизить свист/треск в статике).

## Быстрый запуск (macOS/Linux)

```bash
cd /Users/ev13/Documents/myprojects/ROBOTHAND/robot-hand-controller
./run.sh
```

Что делает `run.sh`:
- подхватывает переменные из `.env` (если файл есть);
- если `SERIAL_PORT` не задан и `DRY_RUN=false`, пытается автонайти порт:
  macOS -> `/dev/cu.usbserial*`, `/dev/cu.usbmodem*`
  Linux/Raspberry Pi -> `/dev/serial/by-id/*`, `/dev/ttyUSB*`, `/dev/ttyACM*`, `/dev/ttyAMA*`
- запускает сервер с дефолтами (`SERIAL_BAUD=9600`, `COMMAND_MODE=single-t`, `SAFE_MOVE_MS=1500`).

Если нужен свой конфиг:

```bash
cd /Users/ev13/Documents/myprojects/ROBOTHAND/robot-hand-controller
cp .env.example .env
# поправьте .env под ваш стенд
./run.sh
```

## Запуск вручную (старый способ)

```bash
cd /Users/ev13/Documents/myprojects/ROBOTHAND/robot-hand-controller
SERIAL_PORT=/dev/cu.usbserial-XXXX \
SERIAL_BAUD=9600 \
go run ./cmd/robot-hand-controller
```

## Внешний simulator UI (Linux)

Сервер не отдает `index.html`. Он только исполняет JSON-команды по WebSocket.

Файл клиента лежит отдельно:

```text
simulator/index.html
```

Схема подключения:

1. На ноутбуке с рукой запустите сервер:
```bash
cd /Users/ev13/Documents/myprojects/ROBOTHAND/robot-hand-controller
SERIAL_PORT=/dev/cu.usbserial-XXXX SERIAL_BAUD=9600 go run ./cmd/robot-hand-controller
```
2. Узнайте IP этого ноутбука в Wi-Fi (macOS):
```bash
ipconfig getifaddr en0
```
3. На Linux-ноутбуке откройте локально файл `simulator/index.html` (как обычный файл в браузере).
4. В поле `WS URL` укажите:
```text
ws://<IP_ноутбука_с_сервером>:8081/ws
```
5. Нажмите `Connect`, потом `Apply`.

Что отправляет `Apply`:

```json
{"type":"move","servos":[{"id":1,"signal":...},...,{"id":21,"signal":...}]}
```

Если пока тест без железа:

```bash
DRY_RUN=true go run ./cmd/robot-hand-controller
```

## Raspberry Pi Zero 2 W

Сервер переносится напрямую. `./run.sh` на Raspberry Pi теперь сам ищет serial среди
`/dev/serial/by-id/*`, `/dev/ttyUSB*`, `/dev/ttyACM*`, `/dev/ttyAMA*`.

Если автоопределение не сработало, посмотрите доступные устройства:

```bash
ls /dev/serial/by-id/* /dev/ttyUSB* /dev/ttyACM* /dev/ttyAMA* 2>/dev/null
```

и задайте порт явно:

```bash
SERIAL_PORT=/dev/ttyUSB0 ./run.sh
```
