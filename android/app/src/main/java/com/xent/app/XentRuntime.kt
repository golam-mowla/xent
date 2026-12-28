package com.xent.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.io.File

/**
 * Shared process-wide XentEngine holder so MainActivity and XentForegroundService share one HTTPS/UDP instance.
 */
object XentRuntime {
    const val EVENTS_CHANNEL_ID = "xent_events"
    const val SERVICE_CHANNEL_ID = "xent_service"

    @Volatile
    private var engineInstance: XentEngine? = null

    fun getOrCreateEngine(context: Context): XentEngine {
        engineInstance?.let { return it }
        synchronized(this) {
            engineInstance?.let { return it }
            val appCtx = context.applicationContext
            ensureChannels(appCtx)
            val defaultAlias = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android Device"
            val dataDir = File(appCtx.filesDir, "xent")
            val downloadDir = appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?.let { File(it, "Xent") }
                ?: File(appCtx.filesDir, "downloads")

            val engine = XentEngine(
                dataDir = dataDir,
                downloadDir = downloadDir,
                defaultAlias = defaultAlias,
                context = appCtx,
                enableUdpDiscovery = true
            )
            engine.onIncomingNotify = { peerId, title, body ->
                showEventNotification(appCtx, engine, peerId, title, body)
            }
            engine.onFileReceivedComplete = { filePath ->
                XentMedia.mirrorToPublicDownloads(appCtx, File(filePath))
            }
            engine.start()
            engineInstance = engine
            return engine
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(NotificationManager::class.java) ?: return
            mgr.createNotificationChannel(
                NotificationChannel(
                    EVENTS_CHANNEL_ID,
                    "Xent Messages & Transfers",
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
            mgr.createNotificationChannel(
                NotificationChannel(
                    SERVICE_CHANNEL_ID,
                    "Xent Background LAN Service",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    fun showEventNotification(context: Context, engine: XentEngine, peerId: String?, title: String, body: String) {
        if (!engine.store.getSettings().soundEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!peerId.isNullOrBlank()) putExtra("open_peer_id", peerId)
        }
        val reqCode = (peerId ?: title).hashCode()
        val pi = PendingIntent.getActivity(
            context, reqCode, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, EVENTS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_xent)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 100_000).toInt(), notif)
        }
    }

    fun syncForegroundService(context: Context, enabled: Boolean) {
        val intent = Intent(context, XentForegroundService::class.java)
        if (enabled) {
            runCatching { ContextCompat.startForegroundService(context, intent) }
        } else {
            runCatching { context.stopService(intent) }
        }
    }
}
