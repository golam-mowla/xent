package com.xent.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.xent.app.ui.XentAppScreen
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.net.URLConnection

data class IncomingShareRequest(
    val id: Long = System.currentTimeMillis(),
    val uris: List<Uri> = emptyList(),
    val sharedText: String? = null
)

class MainActivity : ComponentActivity() {
    private lateinit var engine: XentEngine
    private val shareQueue = MutableStateFlow<IncomingShareRequest?>(null)
    private val openPeerQueue = MutableStateFlow<String?>(null)

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        engine = XentRuntime.getOrCreateEngine(applicationContext)
        requestNotificationPermissionIfNeeded()
        XentRuntime.syncForegroundService(applicationContext, engine.store.getSettings().backgroundService)
        processShareIntent(intent)

        setContent {
            XentAppScreen(
                engine = engine,
                shareQueue = shareQueue,
                onConsumeShare = { shareQueue.value = null },
                openPeerQueue = openPeerQueue,
                onConsumeOpenPeer = { openPeerQueue.value = null },
                onToggleBackgroundService = { enabled ->
                    engine.store.updateSettings { it.copy(backgroundService = enabled) }
                    XentRuntime.syncForegroundService(applicationContext, enabled)
                },
                onOpenReceivedFile = { path -> openLocalFile(path) },
                onShareReceivedFile = { path -> XentMedia.shareLocalFile(this, path) },
                onOpenUrl = { rawUrl -> openExternalBrowser(rawUrl) }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processShareIntent(intent)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun processShareIntent(intent: Intent?) {
        intent ?: return
        intent.getStringExtra("open_peer_id")?.takeIf { it.isNotBlank() }?.let { pid ->
            openPeerQueue.value = pid
        }
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (streamUri != null) {
                    shareQueue.value = IncomingShareRequest(uris = listOf(streamUri))
                } else if (!text.isNullOrBlank()) {
                    shareQueue.value = IncomingShareRequest(sharedText = text)
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!list.isNullOrEmpty()) {
                    shareQueue.value = IncomingShareRequest(uris = list)
                }
            }
        }
    }

    private fun openLocalFile(path: String): String? {
        val file = File(path)
        if (!file.exists()) return "File not found on device"
        return runCatching {
            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
            val mime = URLConnection.guessContentTypeFromName(file.name) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Open ${file.name}"))
            null
        }.getOrElse { it.message ?: "No app available to open file" }
    }

    private fun openExternalBrowser(rawUrl: String): String? = runCatching {
        val normalized = if (rawUrl.startsWith("http://", true) || rawUrl.startsWith("https://", true)) {
            rawUrl
        } else {
            "https://$rawUrl"
        }
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
        null
    }.getOrElse { it.message ?: "No browser found to open link" }
}
