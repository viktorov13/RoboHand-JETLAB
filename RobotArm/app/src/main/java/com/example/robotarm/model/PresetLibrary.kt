package com.example.robotarm.model

data class SavedPreset(
    val id: String,
    val name: String,
    val servoSignals: Map<Int, Int>,
    val isBuiltIn: Boolean = false
)

private fun signalPreset(
    id: String,
    name: String,
    servoSignals: Map<Int, Int>
): SavedPreset {
    return SavedPreset(
        id = id,
        name = name,
        servoSignals = servoSignals.toSortedMap(),
        isBuiltIn = true
    )
}

val builtInPresets = listOf(
    signalPreset(
        id = "builtin-open",
        name = "Открытая ладонь",
        servoSignals = mapOf(
            1 to 950, 2 to 600, 3 to 1200, 4 to 1100, 5 to 1100, 6 to 1750, 7 to 1200,
            8 to 1500, 9 to 700, 10 to 2100, 11 to 1000, 12 to 1000, 13 to 1000, 14 to 1950,
            15 to 1200, 16 to 1000, 17 to 800, 18 to 2000, 19 to 500, 20 to 1000, 21 to 700
        )
    ),
    signalPreset(
        id = "builtin-fist",
        name = "First",
        servoSignals = mapOf(
            1 to 600, 2 to 1700, 3 to 2000, 4 to 1900, 5 to 2100, 6 to 1700, 7 to 1700,
            8 to 2400, 9 to 1900, 10 to 1400, 11 to 1900, 12 to 2000, 13 to 2300, 14 to 1200,
            15 to 1200, 16 to 1000, 17 to 800, 18 to 1700, 19 to 800, 20 to 1900, 21 to 1500
        )
    ),
    signalPreset(
        id = "builtin-goat",
        name = "Коза",
        servoSignals = mapOf(
            1 to 900, 2 to 700, 3 to 1300, 4 to 1200, 5 to 1250, 6 to 1900, 7 to 1700,
            8 to 2400, 9 to 1900, 10 to 1800, 11 to 1900, 12 to 2000, 13 to 2300, 14 to 1850,
            15 to 1200, 16 to 1000, 17 to 800, 18 to 1900, 19 to 550, 20 to 1850, 21 to 1450
        )
    ),
    signalPreset(
        id = "builtin-ok",
        name = "OK",
        servoSignals = mapOf(
            1 to 900, 2 to 700, 3 to 1200, 4 to 1200, 5 to 1250, 6 to 1250, 7 to 1200,
            8 to 1650, 9 to 850, 10 to 1400, 11 to 1000, 12 to 1000, 13 to 1000, 14 to 1900,
            15 to 1300, 16 to 2200, 17 to 2000, 18 to 1700, 19 to 800, 20 to 1900, 21 to 1500
        )
    ),
    signalPreset(
        id = "builtin-fixiki",
        name = "Фиксики",
        servoSignals = mapOf(
            1 to 600, 2 to 1700, 3 to 2000, 4 to 1900, 5 to 2100, 6 to 1700, 7 to 1700,
            8 to 2400, 9 to 1900, 10 to 500, 11 to 1000, 12 to 1000, 13 to 1000, 14 to 2000,
            15 to 1200, 16 to 1000, 17 to 800, 18 to 2000, 19 to 1000, 20 to 1000, 21 to 700
        )
    )
)

val idlePresetSignals: Map<Int, Int> = builtInPresets
    .first { it.id == "builtin-open" }
    .servoSignals
