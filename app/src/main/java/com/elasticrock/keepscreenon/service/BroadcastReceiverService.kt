package com.elasticrock.keepscreenon.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.elasticrock.keepscreenon.data.repository.KeepScreenOnRepository
import com.elasticrock.keepscreenon.data.repository.PermissionsRepository
import com.elasticrock.keepscreenon.util.NotificationHelper
import com.elasticrock.keepscreenon.util.stopMonitorAction
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BroadcastReceiverService : LifecycleService() {
    @Inject lateinit var keepScreenOnRepository: KeepScreenOnRepository
    @Inject lateinit var permissionsRepository: PermissionsRepository

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val result = goAsync()
            lifecycleScope.launch {
                keepScreenOnRepository.disableKeepScreenOn()
            }.invokeOnCompletion { result.finish() }
        }
    }

    private val windowManager by lazy { getSystemService(WindowManager::class.java) }
    private var overlayJob: Job? = null
    private var overlaySession: Int? = null
    private var receiverRegistered = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent == null || intent.action == stopMonitorAction) {
            lifecycleScope.launch {
                keepScreenOnRepository.disableKeepScreenOn()
            }
            return START_NOT_STICKY
        }

        val notification = NotificationHelper().buildKeepScreenOnEnabledNotification(this)
        startForeground(1, notification)

        val session = intent.getIntExtra(EXTRA_OVERLAY_SESSION, 0).takeUnless { it == 0 }
        if (session != null && !keepScreenOnRepository.isOverlaySession(session)) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }

        if (receiverRegistered) {
            unregisterReceiver(eventReceiver)
        }
        val filter = IntentFilter().apply {
            if (intent.getBooleanExtra(EXTRA_MONITOR_BATTERY_LOW, false)) addAction(Intent.ACTION_BATTERY_LOW)
            if (intent.getBooleanExtra(EXTRA_MONITOR_SCREEN_OFF, false)) addAction(Intent.ACTION_SCREEN_OFF)
            if (intent.getBooleanExtra(EXTRA_MONITOR_SHUTDOWN, false)) addAction(Intent.ACTION_SHUTDOWN)
        }
        receiverRegistered = filter.countActions() > 0
        if (receiverRegistered) {
            ContextCompat.registerReceiver(this, eventReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }

        if (overlaySession != session) {
            overlayJob?.cancel()
            overlaySession = session
            overlayJob = session?.let {
                lifecycleScope.launch { keepOverlayOnScreen(it, startId) }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun keepOverlayOnScreen(session: Int, startId: Int) {
        try {
            attachOverlay()?.let { view ->
                try {
                    permissionsRepository.canDrawOverlays.first { !it }
                } finally {
                    windowManager.removeViewImmediate(view)
                }
            }
            if (!keepScreenOnRepository.fallbackToScreenTimeout(session)) {
                stopSelfResult(startId)
            }
        } finally {
            keepScreenOnRepository.onOverlayStopped(session)
        }
    }

    private fun attachOverlay(): View? {
        if (!Settings.canDrawOverlays(this)) return null

        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            LayoutParams.TYPE_PHONE
        }
        val params = LayoutParams(
            1,
            1,
            type,
            LayoutParams.FLAG_KEEP_SCREEN_ON or LayoutParams.FLAG_NOT_FOCUSABLE or
                LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0f
            title = "Keep Screen On overlay"
        }
        return try {
            View(this).also { windowManager.addView(it, params) }
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "Cannot attach the keep-screen-on overlay", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Overlay permission lost while starting", e)
            null
        }
    }

    override fun onDestroy() {
        overlayJob?.cancel()
        if (receiverRegistered) {
            unregisterReceiver(eventReceiver)
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BroadcastReceiverService"
        const val EXTRA_OVERLAY_SESSION = "overlay_session"
        const val EXTRA_MONITOR_BATTERY_LOW = "monitor_battery_low"
        const val EXTRA_MONITOR_SCREEN_OFF = "monitor_screen_off"
        const val EXTRA_MONITOR_SHUTDOWN = "monitor_shutdown"
    }
}
