package com.example.robotarm.model

// --- МОДЕЛИ ДАННЫХ ---
data class ServoConfig(
    val id: String,
    val name: String,
    var value: Float,
    val min: Float,
    val max: Float
)

data class FingerConfig(
    val name: String,
    val servos: List<ServoConfig>
)

data class ServoSignalRange(
    val min: Int,
    val max: Int
)

val servoSignalRanges = mapOf(
    1 to ServoSignalRange(600, 950),
    2 to ServoSignalRange(600, 1700),
    3 to ServoSignalRange(1200, 2000),
    4 to ServoSignalRange(1100, 1900),
    5 to ServoSignalRange(1100, 2100),
    6 to ServoSignalRange(1100, 2300),
    7 to ServoSignalRange(1200, 1700),
    8 to ServoSignalRange(1500, 2400),
    9 to ServoSignalRange(700, 1900),
    10 to ServoSignalRange(500, 2300),
    11 to ServoSignalRange(1000, 1900),
    12 to ServoSignalRange(1000, 2000),
    13 to ServoSignalRange(1000, 2300),
    14 to ServoSignalRange(1000, 2000),
    15 to ServoSignalRange(1200, 1900),
    16 to ServoSignalRange(1000, 2200),
    17 to ServoSignalRange(800, 2000),
    18 to ServoSignalRange(1100, 2000),
    19 to ServoSignalRange(500, 1000),
    20 to ServoSignalRange(1000, 1900),
    21 to ServoSignalRange(700, 1500)
)

fun percentToServoSignal(servoId: Int, percent: Int): Int {
    val range = servoSignalRanges[servoId] ?: error("Unknown servo id: $servoId")
    val safePercent = percent.coerceIn(0, 100)
    return range.min + ((range.max - range.min) * safePercent) / 100
}

fun servoSignalToPercent(servoId: Int, signal: Int): Int {
    val range = servoSignalRanges[servoId] ?: error("Unknown servo id: $servoId")
    val safeSignal = signal.coerceIn(range.min, range.max)
    return ((safeSignal - range.min) * 100) / (range.max - range.min)
}

fun defaultServoPercents(): Map<Int, Int> {
    return idlePresetSignals.mapValues { (servoId, signal) ->
        servoSignalToPercent(servoId, signal)
    }
}

val sampleFingers = listOf(
    FingerConfig("Мизинец", listOf(
        ServoConfig("s1", "S1 - Движение части ладони вперед-назад", 0f, 0f, 100f),
        ServoConfig("s2", "S2 - Отклонение мизинца", 50f, 0f, 100f),
        ServoConfig("s3", "S3 - Ближняя фаланга", 0f, 0f, 100f),
        ServoConfig("s4", "S4 - Средняя фаланга", 0f, 0f, 100f),
        ServoConfig("s5", "S5 - Дальняя фаланга", 0f, 0f, 100f)
    )),

    FingerConfig("Безымянный палец", listOf(
        ServoConfig("s6", "S6 - Отклонение", 50f, 0f, 100f),
        ServoConfig("s7", "S7 - Ближняя фаланга", 0f, 0f, 100f),
        ServoConfig("s8", "S8 - Средняя фаланга", 0f, 0f, 100f),
        ServoConfig("s9", "S9 - Дальняя фаланга", 0f, 0f, 100f)
    )),

    FingerConfig("Средний палец", listOf(
        ServoConfig("s10", "S10 - Отклонение", 50f, 0f, 100f),
        ServoConfig("s11", "S11 - Ближняя фаланга", 0f, 0f, 100f),
        ServoConfig("s12", "S12 - Средняя фаланга", 0f, 0f, 100f),
        ServoConfig("s13", "S13 - Дальняя фаланга", 0f, 0f, 100f)
    )),

    FingerConfig("Указательный палец", listOf(
        ServoConfig("s14", "S14 - Отклонение", 50f, 0f, 100f),
        ServoConfig("s15", "S15 - Ближняя фаланга", 0f, 0f, 100f),
        ServoConfig("s16", "S16 - Средняя фаланга", 0f, 0f, 100f),
        ServoConfig("s17", "S17 - Дальняя фаланга", 0f, 0f, 100f)
    )),

    FingerConfig("Большой палец", listOf(
        ServoConfig("s18", "S18 - Вращение основания", 0f, 0f, 100f),
        ServoConfig("s19", "S19 - Ближняя фаланга", 0f, 0f, 100f),
        ServoConfig("s20", "S20 - Средняя фаланга", 0f, 0f, 100f),
        ServoConfig("s21", "S21 - Дальняя фаланга", 0f, 0f, 100f)
    ))
)
