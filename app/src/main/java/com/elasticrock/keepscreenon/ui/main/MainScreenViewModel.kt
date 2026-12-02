package com.elasticrock.keepscreenon.ui.main

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elasticrock.keepscreenon.data.model.KeepScreenOnState
import com.elasticrock.keepscreenon.data.repository.KeepScreenOnRepository
import com.elasticrock.keepscreenon.data.repository.PermissionsRepository
import com.elasticrock.keepscreenon.data.repository.PreferencesRepository
import com.elasticrock.keepscreenon.data.repository.ScreenTimeoutRepository
import com.elasticrock.keepscreenon.ui.glance.Widget
import com.elasticrock.keepscreenon.ui.glance.WidgetReceiver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class MainScreenViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val permissionsRepository: PermissionsRepository,
    screenTimeoutRepository: ScreenTimeoutRepository,
    private val keepScreenOnRepository: KeepScreenOnRepository,
    @ApplicationContext private val context: Context
): ViewModel() {
    private val _isRestoreWhenBatteryLowEnabled = preferencesRepository.listenForBatteryLow
    private val _isRestoreWhenScreenOffEnabled = preferencesRepository.listenForScreenOff
    private val _isRestoreOnShutdown = preferencesRepository.listenForShutdown
    private val _maxTimeout = preferencesRepository.maximumTimeout
    private val _isTileAdded = preferencesRepository.isTileAdded
    private val _openCount = preferencesRepository.openCount
    private val _displayReviewPrompt = MutableStateFlow(false)
    private val _isNotificationPermissionDeniedPermanently = permissionsRepository.isNotificationPermissionDeniedPermanently
    private val _keepScreenOnState = keepScreenOnRepository.keepScreenOnState
    private val _canWriteSystemSettings = permissionsRepository.canWriteSystemSettings
    private val _isIgnoringBatteryOptimizations = permissionsRepository.isIgnoringBatteryOptimizations
    private val _isNotificationPermissionGranted = permissionsRepository.isNotificationPermissionGranted
    private val _currentScreenTimeout = screenTimeoutRepository.currentScreenTimeout
    private val _addTileDialogOpen = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            preferencesRepository.incrementOpenCount()
            _openCount.collect { openCount ->
                if (openCount >= 10) {
                    _displayReviewPrompt.value = true
                }
            }
        }
    }

    private val _state = MutableStateFlow(MainScreenState())
    val state = combine(
        _state,
        _isRestoreWhenBatteryLowEnabled,
        _isRestoreWhenScreenOffEnabled,
        _maxTimeout,
        _isTileAdded,
        _displayReviewPrompt,
        _isNotificationPermissionDeniedPermanently,
        _keepScreenOnState,
        _canWriteSystemSettings,
        _isIgnoringBatteryOptimizations,
        _isNotificationPermissionGranted,
        _currentScreenTimeout,
        _addTileDialogOpen,
        _isRestoreOnShutdown,
        preferencesRepository.overlayMode
    ) { flowArray ->
        val state = flowArray[0] as MainScreenState
        val isRestoreWhenBatteryLowEnabled = flowArray[1] as Boolean
        val isRestoreWhenScreenOffEnabled = flowArray[2] as Boolean
        val maxTimeout = flowArray[3] as Int
        val isTileAdded = flowArray[4] as Boolean
        val displayReviewPrompt = flowArray[5] as Boolean
        val isNotificationPermissionDeniedPermanently = flowArray[6] as Boolean
        val keepScreenOnState = flowArray[7] as KeepScreenOnState
        val canWriteSystemSettings = flowArray[8] as Boolean
        val isIgnoringBatteryOptimizations = flowArray[9] as Boolean
        val isNotificationPermissionGranted = flowArray[10] as Boolean
        val currentScreenTimeout = flowArray[11] as Int
        val addTileDialogOpen = flowArray[12] as Boolean
        val isRestoreOnShutdown = flowArray[13] as Boolean
        val overlayMode = flowArray[14] as Boolean
        state.copy(
            isRestoreWhenBatteryLowEnabled = isRestoreWhenBatteryLowEnabled,
            isRestoreWhenScreenOffEnabled = isRestoreWhenScreenOffEnabled,
            isRestoreOnShutdown = isRestoreOnShutdown,
            maxTimeout = maxTimeout,
            isTileAdded = isTileAdded,
            displayReviewPrompt = displayReviewPrompt,
            isNotificationPermissionDeniedPermanently = isNotificationPermissionDeniedPermanently,
            keepScreenOnState = keepScreenOnState,
            canWriteSystemSettings = canWriteSystemSettings,
            overlayMode = overlayMode,
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
            isNotificationPermissionGranted = isNotificationPermissionGranted,
            currentScreenTimeout = currentScreenTimeout,
            addTileDialogOpen = addTileDialogOpen
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainScreenState())

    private val _addWidgetMutex = Mutex()

    fun onRestoreWhenBatteryLowChange(value: Boolean) {
        viewModelScope.launch {
            preferencesRepository.saveListenForBatteryLow(value)
        }
    }

    fun onRestoreWhenScreenOffChange(value: Boolean) {
        viewModelScope.launch {
            preferencesRepository.saveListenForScreenOff(value)
        }
    }

    fun onRestoreOnShutdownChange(value: Boolean) {
        viewModelScope.launch {
            preferencesRepository.saveListenForShutdown(value)
        }
    }

    fun onMaxTimeoutChange(value: Int) {
        viewModelScope.launch {
            preferencesRepository.saveMaximumTimeout(value)
        }
    }

    fun onOverlayModeChange(value: Boolean) {
        viewModelScope.launch {
            keepScreenOnRepository.setOverlayMode(value)
        }
    }

    fun onNotificationDeniedPermanentlyChange(value: Boolean) {
        viewModelScope.launch {
            permissionsRepository.saveIsNotificationPermissionDeniedPermanently(value)
        }
    }

    fun onKeepScreenOnDisabled() {
        viewModelScope.launch {
            keepScreenOnRepository.disableKeepScreenOn()
        }
    }

    fun onKeepScreenOnEnabled() {
        viewModelScope.launch {
            keepScreenOnRepository.enableKeepScreenOn()
        }
    }

    fun onAddTileDialogOpen() {
        _addTileDialogOpen.value = true
    }

    fun onAddTileDialogClose() {
        _addTileDialogOpen.value = false
    }

    fun onAddWidget() {
        viewModelScope.launch {
            _addWidgetMutex.withLock {
                GlanceAppWidgetManager(context).requestPinGlanceAppWidget(
                    receiver = WidgetReceiver::class.java,
                    preview = Widget(),
                    previewState = DpSize(245.dp, 115.dp)
                )
            }
        }
    }
}
