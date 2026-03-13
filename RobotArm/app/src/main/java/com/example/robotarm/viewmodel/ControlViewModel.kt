package com.example.robotarm.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.robotarm.data.BaseResponse
import com.example.robotarm.data.BatchServoRequest
import com.example.robotarm.data.LocalRobotStateStore
import com.example.robotarm.data.NetworkClient
import com.example.robotarm.data.ServoPosition
import com.example.robotarm.data.extractApiMessage
import com.example.robotarm.data.extractNetworkMessage
import com.example.robotarm.model.defaultServoPercents
import com.example.robotarm.model.percentToServoSignal
import com.example.robotarm.model.servoSignalToPercent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ControlNotice(
    val message: String,
    val isError: Boolean
)

class ControlViewModel : ViewModel() {
    private val _draftState = MutableStateFlow(defaultServoPercents())
    val draftState: StateFlow<Map<Int, Int>> = _draftState.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _notice = MutableStateFlow<ControlNotice?>(null)
    val notice: StateFlow<ControlNotice?> = _notice.asStateFlow()

    fun updateServoPosition(servoId: Int, position: Int) {
        _draftState.value = _draftState.value.toMutableMap().apply {
            put(servoId, position)
        }
    }

    fun loadServoSignals(servoSignals: Map<Int, Int>) {
        _draftState.value = defaultServoPercents().toMutableMap().apply {
            servoSignals.forEach { (servoId, signal) ->
                put(servoId, servoSignalToPercent(servoId, signal))
            }
        }
        _notice.value = null
    }

    fun applyChanges(context: Context) {
        _isSending.value = true
        _notice.value = null

        val servosList = _draftState.value.toSortedMap().map { (id, pos) ->
            ServoPosition(servo = id, position = percentToServoSignal(id, pos))
        }
        val request = BatchServoRequest(servos = servosList, time = 1000)
        val historySignals = servosList.associate { it.servo to it.position }

        NetworkClient.getApi(context).moveServos(request).enqueue(object : Callback<BaseResponse> {
            override fun onResponse(call: Call<BaseResponse>, response: Response<BaseResponse>) {
                _isSending.value = false
                _notice.value = if (response.isSuccessful && response.body()?.result == "ok") {
                    val timestamp = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date())
                    LocalRobotStateStore.addHistoryRecord(
                        context,
                        "Ручное управление $timestamp",
                        historySignals
                    )
                    ControlNotice("Команда отправлена на контроллер", isError = false)
                } else {
                    ControlNotice(
                        response.body()?.error
                            ?: response.extractApiMessage("Не удалось применить положение"),
                        isError = true
                    )
                }
            }

            override fun onFailure(call: Call<BaseResponse>, t: Throwable) {
                _isSending.value = false
                _notice.value = ControlNotice(
                    "Нет связи с контроллером: ${t.extractNetworkMessage("ошибка сети")}",
                    isError = true
                )
            }
        })
    }

    fun resetToIdle() {
        _draftState.value = defaultServoPercents()
        _notice.value = ControlNotice(
            "Idle-положение выставлено в бегунках. Нажмите «Применить», чтобы отправить его на руку.",
            isError = false
        )
    }
}
