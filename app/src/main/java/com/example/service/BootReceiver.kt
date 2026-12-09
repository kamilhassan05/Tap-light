package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settingsFlow.first()
                if (settings.serviceEnabled) {
                    val serviceIntent = Intent(appContext, KnockDetectorService::class.java).apply {
                        action = KnockDetectorService.ACTION_START
                    }
                    try {
                        ContextCompat.startForegroundService(appContext, serviceIntent)
                    } catch (_: Exception) {
                        // Android 14+ may restrict FGS start from BOOT_COMPLETED depending on OS state
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
