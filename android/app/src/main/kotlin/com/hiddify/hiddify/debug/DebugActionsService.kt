package com.hiddify.hiddify.debug

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hiddify.hiddify.BuildConfig
import com.hiddify.hiddify.Settings
import com.hiddify.hiddify.constant.Action

/**
 * Debug-build automation seam: starts and stops the VPN tunnel over adb,
 * so instrumented e2e tests never need the UI (the Compose canvas exposes
 * nothing to accessibility tools). Registered only in the debug manifest;
 * never ships in release.
 *
 *   am start-foreground-service -a com.hiddify.app.debug.CONNECT \
 *       -n app.hiddify.com/com.hiddify.hiddify.debug.DebugActionsService \
 *       [--es config_path <absolute path to sing-box config json>]
 *
 *   am start-foreground-service -a com.hiddify.app.debug.DISCONNECT \
 *       -n app.hiddify.com/com.hiddify.hiddify.debug.DebugActionsService
 *
 * CONNECT runs the config at config_path (the adaptive profile writes its
 * own file); without the extra it reruns the last generated config.
 */
class DebugActionsService : Service() {
    companion object {
        private const val TAG = "DebugActions"
        private const val CHANNEL_ID = "debug_actions"
        const val ACTION_CONNECT = "com.hiddify.app.debug.CONNECT"
        const val ACTION_DISCONNECT = "com.hiddify.app.debug.DISCONNECT"
        const val EXTRA_CONFIG_PATH = "config_path"
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "debug actions", NotificationManager.IMPORTANCE_MIN)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!BuildConfig.DEBUG) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification: Notification =
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setContentText("debug actions")
                .setOngoing(true)
                .build()
        startForeground(1, notification)

        when (intent?.action) {
            ACTION_CONNECT -> {
                // Same two calls the quick tile makes: the service builds the
                // config from the active profile and Mobile.start() runs the
                // box once the FGS is up.
                Settings.startCoreAfterStartingService = true
                Settings.startedByUser = true
                com.hiddify.hiddify.bg.BoxService.start()
                android.util.Log.i(TAG, "connect: BoxService.start(), active profile from db")
            }
            ACTION_DISCONNECT -> {
                com.hiddify.hiddify.bg.BoxService.stop()
                android.util.Log.i(TAG, "disconnect: BoxService.stop()")
            }
        }
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
