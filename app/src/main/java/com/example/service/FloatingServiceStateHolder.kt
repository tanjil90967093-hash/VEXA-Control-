package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FloatingServiceRuntimeState(
    val isServiceRunning: Boolean = false,
    val isOverlayAttached: Boolean = false,
    val isWakePadVisible: Boolean = false,
    val lastError: String? = null
)

object FloatingServiceStateHolder {
    private val _state = MutableStateFlow(FloatingServiceRuntimeState())
    val state: StateFlow<FloatingServiceRuntimeState> = _state.asStateFlow()

    fun update(
        isServiceRunning: Boolean = _state.value.isServiceRunning,
        isOverlayAttached: Boolean = _state.value.isOverlayAttached,
        isWakePadVisible: Boolean = _state.value.isWakePadVisible,
        lastError: String? = _state.value.lastError
    ) {
        _state.value = FloatingServiceRuntimeState(
            isServiceRunning = isServiceRunning,
            isOverlayAttached = isOverlayAttached,
            isWakePadVisible = isWakePadVisible,
            lastError = lastError
        )
    }
}
