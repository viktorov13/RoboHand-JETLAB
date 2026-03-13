package com.example.robotarm.data

import android.content.Context
import com.example.robotarm.model.SavedPreset
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class HistoryRecord(
    val id: String,
    val date: Long,
    val name: String,
    val servoSignals: Map<Int, Int>
)

object LocalRobotStateStore {
    private const val PREF_NAME = "robot_local_state"
    private const val KEY_CUSTOM_PRESETS_PREFIX = "custom_presets_"
    private const val KEY_HISTORY_PREFIX = "history_"
    private const val MAX_HISTORY_ITEMS = 100

    private val gson = Gson()

    private val _customPresets = MutableStateFlow<List<SavedPreset>>(emptyList())
    val customPresets: StateFlow<List<SavedPreset>> = _customPresets.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryRecord>>(emptyList())
    val history: StateFlow<List<HistoryRecord>> = _history.asStateFlow()

    private var loadedScope: String? = null

    fun ensureLoaded(context: Context) {
        val appContext = context.applicationContext
        val scope = currentScope(appContext)
        if (loadedScope == scope) {
            return
        }

        val prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        _customPresets.value = readCustomPresets(prefs.getString(customPresetsKey(scope), null))
        _history.value = readHistory(prefs.getString(historyKey(scope), null))
        loadedScope = scope
    }

    fun upsertCustomPreset(context: Context, preset: SavedPreset) {
        ensureLoaded(context)
        val updated = _customPresets.value.toMutableList()
        val index = updated.indexOfFirst { it.id == preset.id }
        val storedPreset = preset.copy(isBuiltIn = false)
        if (index >= 0) {
            updated[index] = storedPreset
        } else {
            updated += storedPreset
        }
        _customPresets.value = updated
        persistCustomPresets(context.applicationContext, updated)
    }

    fun deleteCustomPreset(context: Context, id: String) {
        ensureLoaded(context)
        val updated = _customPresets.value.filterNot { it.id == id }
        _customPresets.value = updated
        persistCustomPresets(context.applicationContext, updated)
    }

    fun addHistoryRecord(context: Context, name: String, servoSignals: Map<Int, Int>) {
        ensureLoaded(context)
        val updated = listOf(
            HistoryRecord(
                id = UUID.randomUUID().toString(),
                date = System.currentTimeMillis(),
                name = name,
                servoSignals = servoSignals.toSortedMap()
            )
        ) + _history.value
        val trimmed = updated.take(MAX_HISTORY_ITEMS)
        _history.value = trimmed
        persistHistory(context.applicationContext, trimmed)
    }

    private fun persistCustomPresets(context: Context, presets: List<SavedPreset>) {
        val scope = currentScope(context)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(customPresetsKey(scope), gson.toJson(presets))
            .apply()
    }

    private fun persistHistory(context: Context, history: List<HistoryRecord>) {
        val scope = currentScope(context)
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(historyKey(scope), gson.toJson(history))
            .apply()
    }

    private fun currentScope(context: Context): String {
        return SessionManager.getUserUUID(context)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "guest"
    }

    private fun customPresetsKey(scope: String): String = "$KEY_CUSTOM_PRESETS_PREFIX$scope"

    private fun historyKey(scope: String): String = "$KEY_HISTORY_PREFIX$scope"

    private fun readCustomPresets(json: String?): List<SavedPreset> {
        if (json.isNullOrBlank()) {
            return emptyList()
        }

        return runCatching {
            val type = object : TypeToken<List<SavedPreset>>() {}.type
            gson.fromJson<List<SavedPreset>>(json, type)
                ?.map { it.copy(isBuiltIn = false) }
                ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun readHistory(json: String?): List<HistoryRecord> {
        if (json.isNullOrBlank()) {
            return emptyList()
        }

        return runCatching {
            val type = object : TypeToken<List<HistoryRecord>>() {}.type
            gson.fromJson<List<HistoryRecord>>(json, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }
}
