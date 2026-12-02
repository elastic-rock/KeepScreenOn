package com.elasticrock.keepscreenon.data.repository

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import com.elasticrock.keepscreenon.data.model.KeepScreenOnState
import com.elasticrock.keepscreenon.service.BroadcastReceiverService
import com.elasticrock.keepscreenon.ui.glance.Widget
import com.elasticrock.keepscreenon.util.NotificationHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KeepScreenOnRepository @Inject constructor(
    private val screenTimeoutRepository: ScreenTimeoutRepository,
    private val preferencesRepository: PreferencesRepository,
    permissionsRepository: PermissionsRepository,
    @ApplicationContext private val context: Context
) {
    private val notificationId = 1
    private val sessionLock = Mutex()
    private val overlaySession = MutableStateFlow<Int?>(null)
    private var nextOverlaySession = 1

    val keepScreenOnState = combine(
        permissionsRepository.canWriteSystemSettings,
        screenTimeoutRepository.currentScreenTimeout,
        preferencesRepository.maximumTimeout,
        screenTimeoutRepository.previousScreenTimeout,
        combine(preferencesRepository.overlayMode, permissionsRepository.canDrawOverlays, overlaySession, ::Triple)
    ) { canWrite, currentTimeout, maximumTimeout, previousTimeout, (overlayMode, canDrawOverlays, session) ->
        when {
            session != null -> KeepScreenOnState.Enabled(Int.MAX_VALUE, currentTimeout)
            canWrite && currentTimeout == maximumTimeout -> KeepScreenOnState.Enabled(currentTimeout, previousTimeout)
            overlayMode && canDrawOverlays -> KeepScreenOnState.Disabled(currentTimeout, Int.MAX_VALUE)
            !canWrite -> KeepScreenOnState.PermissionNotGranted(
                if (overlayMode) Settings.ACTION_MANAGE_OVERLAY_PERMISSION else Settings.ACTION_MANAGE_WRITE_SETTINGS
            )
            else -> KeepScreenOnState.Disabled(currentTimeout, maximumTimeout)
        }
    }

    suspend fun enableKeepScreenOn() = withContext(Dispatchers.Main.immediate) {
        sessionLock.withLock {
            if (keepScreenOnState.first() !is KeepScreenOnState.Disabled) return@withLock

            startSession(preferencesRepository.overlayMode.first() && Settings.canDrawOverlays(context))
            Widget().updateAll(context)
        }
    }

    suspend fun disableKeepScreenOn() = withContext(Dispatchers.Main.immediate) {
        sessionLock.withLock {
            stopSession(keepScreenOnState.first())
            Widget().updateAll(context)
        }
    }

    suspend fun setOverlayMode(enabled: Boolean) = withContext(Dispatchers.Main.immediate) {
        sessionLock.withLock {
            val state = keepScreenOnState.first()
            val shouldUseOverlay = enabled && Settings.canDrawOverlays(context)
            val changeSession = state is KeepScreenOnState.Enabled && shouldUseOverlay != (overlaySession.value != null)
            if (changeSession) {
                stopSession(state)
            }
            preferencesRepository.saveOverlayMode(enabled)
            if (changeSession) {
                startSession(shouldUseOverlay)
            }
            Widget().updateAll(context)
        }
    }

    fun isOverlaySession(session: Int): Boolean = overlaySession.value == session

    fun onOverlayStopped(session: Int) {
        overlaySession.compareAndSet(session, null)
    }

    suspend fun fallbackToScreenTimeout(session: Int): Boolean = sessionLock.withLock {
        if (!overlaySession.compareAndSet(session, null)) {
            return@withLock false
        }
        val canWrite = Settings.System.canWrite(context)
        if (canWrite) {
            applyScreenTimeout()
        }
        Widget().updateAll(context)
        canWrite
    }

    private suspend fun startSession(useOverlay: Boolean) {
        if (!useOverlay && !Settings.System.canWrite(context)) return

        val session = if (useOverlay) nextOverlaySession++ else null
        if (session == null) {
            applyScreenTimeout()
        }

        startBroadcastReceiverService(session)
        overlaySession.value = session
    }

    private fun stopSession(state: KeepScreenOnState) {
        if (overlaySession.value != null) {
            overlaySession.value = null
        } else if (state is KeepScreenOnState.Enabled) {
            screenTimeoutRepository.setScreenTimeout(state.previousTimeout)
        }
        context.stopService(Intent(context, BroadcastReceiverService::class.java))
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    private suspend fun applyScreenTimeout() {
        screenTimeoutRepository.savePreviousScreenTimeout(screenTimeoutRepository.currentScreenTimeout.first())
        screenTimeoutRepository.setScreenTimeout(preferencesRepository.maximumTimeout.first())
    }

    private suspend fun startBroadcastReceiverService(overlaySession: Int?) {
        val listenForBatteryLow = preferencesRepository.listenForBatteryLow.first()
        val listenForScreenOff = preferencesRepository.listenForScreenOff.first()
        val listenForShutdown = preferencesRepository.listenForShutdown.first()

        if (overlaySession != null || listenForBatteryLow || listenForScreenOff || listenForShutdown) {
            val intent = Intent(context, BroadcastReceiverService::class.java)
                .putExtra(BroadcastReceiverService.EXTRA_MONITOR_BATTERY_LOW, listenForBatteryLow)
                .putExtra(BroadcastReceiverService.EXTRA_MONITOR_SCREEN_OFF, listenForScreenOff)
                .putExtra(BroadcastReceiverService.EXTRA_MONITOR_SHUTDOWN, listenForShutdown)
            if (overlaySession != null) {
                intent.putExtra(BroadcastReceiverService.EXTRA_OVERLAY_SESSION, overlaySession)
            }
            ContextCompat.startForegroundService(context, intent)
        } else if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            val notification = NotificationHelper().buildKeepScreenOnEnabledNotification(context)
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
