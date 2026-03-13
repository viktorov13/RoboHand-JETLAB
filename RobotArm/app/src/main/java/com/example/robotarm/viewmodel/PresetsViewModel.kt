package com.example.robotarm.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.robotarm.data.BaseResponse
import com.example.robotarm.data.BatchServoRequest
import com.example.robotarm.data.LocalRobotStateStore
import com.example.robotarm.data.NetworkClient
import com.example.robotarm.data.ServoPosition
import com.example.robotarm.data.extractApiMessage
import com.example.robotarm.data.extractNetworkMessage
import com.example.robotarm.model.SavedPreset
import com.example.robotarm.model.builtInPresets
import com.example.robotarm.model.percentToServoSignal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.UUID

data class PresetApplyNotice(
    val message: String,
    val isError: Boolean
)

class PresetsViewModel : ViewModel() {
    private val _presets = MutableStateFlow<List<SavedPreset>>(builtInPresets)
    val presets: StateFlow<List<SavedPreset>> = _presets.asStateFlow()

    private val _isApplying = MutableStateFlow(false)
    val isApplying: StateFlow<Boolean> = _isApplying.asStateFlow()

    private val _applyNotice = MutableStateFlow<PresetApplyNotice?>(null)
    val applyNotice: StateFlow<PresetApplyNotice?> = _applyNotice.asStateFlow()

    init {
        viewModelScope.launch {
            LocalRobotStateStore.customPresets.collect { customPresets ->
                _presets.value = builtInPresets + customPresets
            }
        }
    }

    fun refresh(context: Context) {
        LocalRobotStateStore.ensureLoaded(context)
    }

    fun savePreset(context: Context, id: String?, name: String, positions: Map<Int, Int>) {
        refresh(context)
        val servoSignals = positions.mapValues { (servoId, percent) ->
            percentToServoSignal(servoId, percent)
        }

        LocalRobotStateStore.upsertCustomPreset(
            context,
            SavedPreset(id ?: UUID.randomUUID().toString(), name, servoSignals)
        )
    }

    fun saveServoSignalPreset(context: Context, id: String?, name: String, servoSignals: Map<Int, Int>) {
        refresh(context)
        LocalRobotStateStore.upsertCustomPreset(
            context,
            SavedPreset(id ?: UUID.randomUUID().toString(), name, servoSignals)
        )
    }

    fun deletePreset(context: Context, id: String) {
        refresh(context)
        LocalRobotStateStore.deleteCustomPreset(context, id)
    }

    fun applyPreset(context: Context, id: String) {
        refresh(context)
        val preset = _presets.value.firstOrNull { it.id == id } ?: return

        _isApplying.value = true
        _applyNotice.value = null

        val request = BatchServoRequest(
            servos = preset.servoSignals.toSortedMap().map { (servoId, signal) ->
                ServoPosition(servo = servoId, position = signal)
            },
            time = 1000
        )

        NetworkClient.getApi(context).moveServos(request).enqueue(object : Callback<BaseResponse> {
            override fun onResponse(call: Call<BaseResponse>, response: Response<BaseResponse>) {
                _isApplying.value = false
                _applyNotice.value = if (response.isSuccessful && response.body()?.result == "ok") {
                    LocalRobotStateStore.addHistoryRecord(context, preset.name, preset.servoSignals)
                    PresetApplyNotice("Позиция \"${preset.name}\" отправлена на контроллер", isError = false)
                } else {
                    PresetApplyNotice(
                        response.body()?.error
                            ?: response.extractApiMessage("Не удалось применить \"${preset.name}\""),
                        isError = true
                    )
                }
            }

            override fun onFailure(call: Call<BaseResponse>, t: Throwable) {
                _isApplying.value = false
                _applyNotice.value = PresetApplyNotice(
                    "Не удалось применить \"${preset.name}\": ${t.extractNetworkMessage("ошибка сети")}",
                    isError = true
                )
            }
        })
    }

    fun clearApplyNotice() {
        _applyNotice.value = null
    }
}
