package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.SettingsRepository
import com.example.hardware.FlashlightController
import com.example.hardware.HapticController
import com.example.sensor.AccelerometerMonitor
import com.example.sensor.DetectorStateBus
import com.example.sensor.SurfacePosture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class KnockDetectorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var flashlightController: FlashlightController
    private lateinit var hapticController: HapticController
    private lateinit var accelerometerMonitor: AccelerometerMonitor
    private lateinit var notificationManager: NotificationManager

    private var wakeLock: PowerManager.WakeLock? = null
    private var hapticEnabled: Boolean = true

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        flashlightController = FlashlightController(applicationContext)
        hapticController = HapticController(applicationContext)
        notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        createNotificationChannel()

        accelerometerMonitor = AccelerometerMonitor(
            context = applicationContext,
            onDoubleKnock = { handleDoubleKnock() },
            onPostureOrTorchStateRefresh = { posture, isListening ->
                refreshNotification(
                    torchOn = DetectorStateBus.state.value.isTorchOn,
                    isListening = isListening,
                    posture = posture,
                )
            },
        )

        flashlightController.registerCallback()
        acquireWakeLock()

        serviceScope.launch {
            settingsRepository.settingsFlow.collectLatest { settings ->
                hapticEnabled = settings.hapticEnabled
                accelerometerMonitor.updateSettings(
                    sensitivity = settings.sensitivity,
                    allowFaceDown = settings.allowFaceDown,
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    settingsRepository.setServiceEnabled(false)
                    stopSelfSafely()
                }
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_TORCH -> {
                val newState = flashlightController.toggleTorch()
                if (hapticEnabled) {
                    hapticController.vibrateTorchChanged(newState)
                }
                refreshNotification(
                    torchOn = newState,
                    isListening = DetectorStateBus.state.value.isListeningActive,
                    posture = DetectorStateBus.state.value.posture,
                )
                return START_STICKY
            }
        }

        val initialNotification = buildNotification(
            torchOn = DetectorStateBus.state.value.isTorchOn,
            isListening = DetectorStateBus.state.value.isListeningActive,
            posture = DetectorStateBus.state.value.posture,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        DetectorStateBus.setServiceRunning(true)
        accelerometerMonitor.start()

        return START_STICKY
    }

    override fun onDestroy() {
        accelerometerMonitor.stop()
        flashlightController.unregisterCallback()
        DetectorStateBus.setServiceRunning(false)
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleDoubleKnock() {
        val newTorchState = flashlightController.toggleTorch()
        if (hapticEnabled) {
            hapticController.vibrateTorchChanged(newTorchState)
        }
        refreshNotification(
            torchOn = newTorchState,
            isListening = DetectorStateBus.state.value.isListeningActive,
            posture = DetectorStateBus.state.value.posture,
        )
    }

    private fun stopSelfSafely() {
        accelerometerMonitor.stop()
        DetectorStateBus.setServiceRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "TapLight::KnockSensorWakeLock",
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
            // Safe ignore if already released
        } finally {
            wakeLock = null
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun refreshNotification(
        torchOn: Boolean,
        isListening: Boolean,
        posture: SurfacePosture,
    ) {
        if (!DetectorStateBus.state.value.isServiceRunning) return
        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification(torchOn, isListening, posture),
        )
    }

    private fun buildNotification(
        torchOn: Boolean,
        isListening: Boolean,
        posture: SurfacePosture,
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleTorchIntent = Intent(this, KnockDetectorService::class.java).apply {
            action = ACTION_TOGGLE_TORCH
        }
        val toggleTorchPending = PendingIntent.getService(
            this,
            1,
            toggleTorchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, KnockDetectorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isListening) {
            getString(R.string.notif_title_armed)
        } else if (posture == SurfacePosture.TILTED_INACTIVE) {
            getString(R.string.notif_title_tilted)
        } else {
            getString(R.string.notif_title_armed)
        }

        val body = if (torchOn) {
            getString(R.string.notif_body_torch_on)
        } else {
            getString(R.string.notif_body_torch_off)
        }

        val toggleActionLabel = if (torchOn) {
            getString(R.string.notif_action_toggle_off)
        } else {
            getString(R.string.notif_action_toggle_on)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_flashlight)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAppPending)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, toggleActionLabel, toggleTorchPending)
            .addAction(0, getString(R.string.notif_action_stop), stopPending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "taplight_knock_guard_channel"
        const val NOTIFICATION_ID = 1042

        const val ACTION_START = "com.example.action.START_KNOCK_GUARD"
        const val ACTION_STOP = "com.example.action.STOP_KNOCK_GUARD"
        const val ACTION_TOGGLE_TORCH = "com.example.action.TOGGLE_TORCH"
    }
}
