package com.example.robotarm.ui.theme.screens

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ControlDraftTransfer {
    private val _pendingServoSignals = MutableStateFlow<Map<Int, Int>?>(null)
    val pendingServoSignals: StateFlow<Map<Int, Int>?> = _pendingServoSignals.asStateFlow()

    fun setPendingServoSignals(servoSignals: Map<Int, Int>) {
        _pendingServoSignals.value = servoSignals
    }

    fun clear() {
        _pendingServoSignals.value = null
    }
}
