package com.xent.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xent.app.AndroidUpdateInfo
import com.xent.app.BuildConfig
import com.xent.app.ChatMessage
import com.xent.app.IncomingShareRequest
import com.xent.app.PeerInfo
import com.xent.app.QueuedUploadSource
import com.xent.app.R
import com.xent.app.TransferItem
import com.xent.app.TransferStatus
import com.xent.app.XentEngine
import com.xent.app.XentFormat
import com.xent.app.XentMedia
import com.xent.app.XentSettings
import com.xent.app.XentUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XentAppScreen(
    engine: XentEngine,
    shareQueue: StateFlow<IncomingShareRequest?> = MutableStateFlow(null),
    onConsumeShare: () -> Unit = {},
    openPeerQueue: StateFlow<String?> = MutableStateFlow(null),
    onConsumeOpenPeer: () -> Unit = {},
    onToggleBackgroundService: (Boolean) -> Unit = {},
    onOpenReceivedFile: (String) -> String?,
    onShareReceivedFile: (String) -> String? = { null },
    onOpenUrl: (String) -> String? = { null }
) {
    val settings by engine.store.settingsFlow.collectAsState()
    val peers by engine.store.peersFlow.collectAsState()
    val messages by engine.store.messagesFlow.collectAsState()
    val transfers by engine.store.transfersFlow.collectAsState()
    val incomingOffer by engine.store.incomingOfferFlow.collectAsState()
    val typingMap by engine.store.typingFlow.collectAsState()
    val pendingShare by shareQueue.collectAsState()
    val pendingOpenPeer by openPeerQueue.collectAsState()

    var activePeerId by remember { mutableStateOf<String?>(null) }
    var showSendFilesView by remember { mutableStateOf(false) }
    var preselectedRecipientId by remember { mutableStateOf<String?>(null) }
    var queuedFiles by remember { mutableStateOf<List<QueuedUploadSource>>(emptyList()) }
    var sharedTextPrompt by remember { mutableStateOf<String?>(null) }
    var lightboxImagePath by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showConnectIp by remember { mutableStateOf(false) }
    var showPresenceDialog by remember { mutableStateOf(false) }
    var sendPickerTargetPeerId by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(pendingOpenPeer) {
        val pid = pendingOpenPeer ?: return@LaunchedEffect
        showSendFilesView = false
        activePeerId = pid
        engine.markThreadRead(pid)
        onConsumeOpenPeer()
    }

    LaunchedEffect(pendingShare) {
        val share = pendingShare ?: return@LaunchedEffect
        if (share.uris.isNotEmpty()) {
            val resolved = share.uris.mapNotNull { engine.resolveUriMetadata(it) }
            if (resolved.isNotEmpty()) {
                queuedFiles = (queuedFiles + resolved).distinctBy { it.uriString ?: it.id }
                activePeerId = null
                showSendFilesView = true
                Toast.makeText(context, "${resolved.size} shared file(s) ready to send", Toast.LENGTH_SHORT).show()
            }
        } else if (!share.sharedText.isNullOrBlank()) {
            sharedTextPrompt = share.sharedText
        }
        onConsumeShare()
    }

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val resolved = uris.mapNotNull { engine.resolveUriMetadata(it) }
            val directPeer = sendPickerTargetPeerId
            sendPickerTargetPeerId = null
            if (directPeer != null && resolved.isNotEmpty()) {
                activePeerId = directPeer
                showSendFilesView = false
                engine.markThreadRead(directPeer)
                scope.launch {
                    var sentCount = 0
                    for (src in resolved) {
                        if (engine.sendFileRequest(directPeer, src).isSuccess) sentCount++
                    }
                    if (sentCount > 0) {
                        Toast.makeText(context, "Sending $sentCount file(s)", Toast.LENGTH_SHORT).show()
                    }
                }
            } else if (resolved.isNotEmpty()) {
                queuedFiles = (queuedFiles + resolved).distinctBy { it.uriString ?: it.id }
                showSendFilesView = true
            }
        } else {
            sendPickerTargetPeerId = null
        }
    }

    val chatAttachPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val targetPeerId = activePeerId
        if (uris.isNotEmpty() && targetPeerId != null) {
            val resolved = uris.mapNotNull { engine.resolveUriMetadata(it) }
            if (resolved.isNotEmpty()) {
                scope.launch {
                    var sentCount = 0
                    for (src in resolved) {
                        if (engine.sendFileRequest(targetPeerId, src).isSuccess) sentCount++
                    }
                    if (sentCount > 0) {
                        Toast.makeText(context, "Sending $sentCount file(s)", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    XentTheme(settings.theme) {
        Scaffold(
            topBar = {
                if (activePeerId == null && showSendFilesView) {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { showSendFilesView = false }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        title = { Text("Send Files", fontWeight = FontWeight.SemiBold, fontSize = 18.sp) },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                    )
                } else if (activePeerId == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_xent_logo),
                                    contentDescription = "Xent",
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Xent",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
                                ) {
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            },
            bottomBar = {
                if (activePeerId == null && !showSendFilesView) {
                    val isDarkTheme = settings.theme == "dark" ||
                        (settings.theme != "light" && androidx.compose.foundation.isSystemInDarkTheme())
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showPresenceDialog = true }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PeerAvatarBadge(
                                        alias = settings.alias,
                                        displayName = settings.alias,
                                        status = settings.status,
                                        online = settings.status != "offline",
                                        sizeDp = 36,
                                        ringColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = settings.alias,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (settings.statusMessage.isNotBlank()) {
                                                settings.statusMessage
                                            } else {
                                                "${formatPresenceLabel(settings.status)} · Port ${engine.boundPort}"
                                            },
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    engine.store.updateSettings { s ->
                                        s.copy(theme = if (isDarkTheme) "light" else "dark")
                                    }
                                }) {
                                    Icon(
                                        if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = "Toggle theme",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { showSettings = true }) {
                                    Icon(
                                        Icons.Default.Settings,
                                        contentDescription = "Settings",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                val chatPeerId = activePeerId
                if (chatPeerId != null) {
                    val peer = peers.firstOrNull { it.deviceId == chatPeerId }
                    ChatThreadScreen(
                        peerId = chatPeerId,
                        peer = peer,
                        settings = settings,
                        messages = messages.filter { it.threadPeerId == chatPeerId },
                        transfers = transfers.filter { it.senderId == chatPeerId || it.receiverId == chatPeerId },
                        isTyping = (typingMap[chatPeerId] ?: 0L) > System.currentTimeMillis() - 3500L,
                        onBack = { activePeerId = null },
                        onSendMessage = { txt, quote -> engine.sendMessage(chatPeerId, txt, quote) },
                        onTyping = { engine.sendTyping(chatPeerId) },
                        onMarkRead = { engine.markThreadRead(chatPeerId) },
                        onRetryMessage = { engine.retryMessage(it) },
                        onEditMessage = { id, content -> engine.editMessage(chatPeerId, id, content) },
                        onDeleteMessage = { id -> engine.deleteMessage(chatPeerId, id) },
                        onReaction = { id, emoji -> engine.toggleReaction(chatPeerId, id, emoji) },
                        onPickFilesForPeer = {
                            if (peer?.online == true) {
                                chatAttachPicker.launch(arrayOf("*/*"))
                            } else {
                                Toast.makeText(context, "Device is offline; connect first to send files.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onPauseTransfer = { engine.pauseTransfer(it) },
                        onResumeTransfer = { engine.resumeTransfer(it) },
                        onCancelTransfer = { engine.cancelTransfer(it) },
                        onAcceptTransfer = { engine.respondToOffer(it, true) },
                        onDeclineTransfer = { engine.respondToOffer(it, false) },
                        onOpenFile = { path ->
                            if (XentMedia.isImageFile(path)) {
                                lightboxImagePath = path
                            } else {
                                val err = onOpenReceivedFile(path)
                                if (err != null) Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onShareFile = { path ->
                            val err = onShareReceivedFile(path)
                            if (err != null) Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                        },
                        onToggleFavorite = {
                            engine.store.updateSettings { s ->
                                val fav = if (s.favoritePeers.contains(chatPeerId)) s.favoritePeers - chatPeerId else s.favoritePeers + chatPeerId
                                s.copy(favoritePeers = fav)
                            }
                        },
                        onRenamePeer = { newNick -> engine.store.setPeerNickname(chatPeerId, newNick) },
                        onClearChat = { engine.store.clearThread(chatPeerId) },
                        onDeletePeer = {
                            engine.store.deletePeer(chatPeerId)
                            activePeerId = null
                            if (preselectedRecipientId == chatPeerId) preselectedRecipientId = null
                        },
                        onOpenUrl = { url ->
                            val err = onOpenUrl(url)
                            if (err != null) Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                        }
                    )
                } else if (showSendFilesView) {
                    SendFilesScreen(
                        peers = peers,
                        settings = settings,
                        queuedFiles = queuedFiles,
                        selectedPeerId = preselectedRecipientId,
                        onSelectPeer = { preselectedRecipientId = it },
                        onPickFiles = {
                            sendPickerTargetPeerId = null
                            multiFilePicker.launch(arrayOf("*/*"))
                        },
                        onRemoveFile = { id -> queuedFiles = queuedFiles.filterNot { it.id == id } },
                        onSendAll = { targetPeerId ->
                            val filesSnapshot = queuedFiles
                            queuedFiles = emptyList()
                            showSendFilesView = false
                            activePeerId = targetPeerId
                            engine.markThreadRead(targetPeerId)
                            scope.launch {
                                for (f in filesSnapshot) {
                                    engine.sendFileRequest(targetPeerId, f)
                                }
                            }
                        }
                    )
                } else {
                    DevicesHomeScreen(
                        peers = peers,
                        messages = messages,
                        settings = settings,
                        onOpenChat = { peerId ->
                            activePeerId = peerId
                            engine.markThreadRead(peerId)
                        },
                        onSendFilesToPeer = { peerId ->
                            val peer = peers.firstOrNull { it.deviceId == peerId }
                            if (peer?.online == true) {
                                sendPickerTargetPeerId = peerId
                                multiFilePicker.launch(arrayOf("*/*"))
                            } else {
                                Toast.makeText(context, "Device is offline; connect first to send files.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onRenamePeer = { peerId, newNick -> engine.store.setPeerNickname(peerId, newNick) },
                        onToggleFavorite = { peerId ->
                            engine.store.updateSettings { s ->
                                val fav = if (s.favoritePeers.contains(peerId)) {
                                    s.favoritePeers - peerId
                                } else {
                                    s.favoritePeers + peerId
                                }
                                s.copy(favoritePeers = fav)
                            }
                        },
                        onToggleBlocked = { peerId ->
                            engine.store.updateSettings { s ->
                                val blk = if (s.blockedPeers.contains(peerId)) {
                                    s.blockedPeers - peerId
                                } else {
                                    s.blockedPeers + peerId
                                }
                                s.copy(blockedPeers = blk, favoritePeers = s.favoritePeers - peerId)
                            }
                        },
                        onDeletePeer = { peerId ->
                            engine.store.deletePeer(peerId)
                            if (activePeerId == peerId) activePeerId = null
                            if (preselectedRecipientId == peerId) preselectedRecipientId = null
                        },
                        onRescan = {
                            engine.rescanNetwork()
                            Toast.makeText(context, "Scanning LAN...", Toast.LENGTH_SHORT).show()
                        },
                        onConnectIp = { showConnectIp = true }
                    )
                }
            }
        }

        if (incomingOffer != null) {
            val offer = incomingOffer!!
            AlertDialog(
                onDismissRequest = { },
                title = { Text("Incoming File Offer") },
                text = {
                    Column {
                        Text("${offer.senderName} wants to send you:")
                        Spacer(Modifier.height(8.dp))
                        Text(offer.fileName, fontWeight = FontWeight.SemiBold)
                        Text(
                            XentFormat.formatBytes(offer.fileSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        engine.respondToOffer(offer.transferId, accept = true)
                        showSendFilesView = false
                        activePeerId = offer.senderId
                        engine.markThreadRead(offer.senderId)
                    }) {
                        Text("Accept")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { engine.respondToOffer(offer.transferId, accept = false) }) {
                        Text("Decline")
                    }
                }
            )
        }

        if (showPresenceDialog) {
            var msgDraft by remember(settings.statusMessage) { mutableStateOf(settings.statusMessage) }
            AlertDialog(
                onDismissRequest = { showPresenceDialog = false },
                title = { Text("Availability Status") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("available" to "Available", "busy" to "Busy", "away" to "Away", "offline" to "Appear Offline")
                            .forEach { (st, lbl) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            engine.store.updateSettings { it.copy(status = st, statusMessage = msgDraft.trim()) }
                                            showPresenceDialog = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(statusDotColor(st, st != "offline"))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(lbl, modifier = Modifier.weight(1f), fontWeight = if (settings.status == st) FontWeight.SemiBold else FontWeight.Normal)
                                    if (settings.status == st) {
                                        Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        OutlinedTextField(
                            value = msgDraft,
                            onValueChange = { if (it.length <= 80) msgDraft = it },
                            label = { Text("Status message") },
                            placeholder = { Text("What's your status?") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        engine.store.updateSettings { it.copy(statusMessage = msgDraft.trim()) }
                        showPresenceDialog = false
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showPresenceDialog = false }) { Text("Cancel") }
                }
            )
        }

        if (showConnectIp) {
            ConnectByIpDialog(
                onDismiss = { showConnectIp = false },
                onConnect = { ipText ->
                    scope.launch {
                        val res = engine.addPeerByIp(ipText)
                        if (res.isSuccess) {
                            Toast.makeText(context, "Connected to ${res.getOrNull()?.alias}", Toast.LENGTH_SHORT).show()
                            showConnectIp = false
                        } else {
                            Toast.makeText(context, "Failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            )
        }

        if (showSettings) {
            SettingsDialog(
                settings = settings,
                peers = peers,
                boundPort = engine.boundPort,
                downloadPath = engine.downloadDir.absolutePath,
                fingerprint = engine.tls.fingerprintHex,
                onDismiss = { showSettings = false },
                onSaveAlias = { alias -> engine.store.updateSettings { it.copy(alias = alias.trim()) } },
                onSetTheme = { theme -> engine.store.updateSettings { it.copy(theme = theme) } },
                onSetStatus = { st -> engine.store.updateSettings { it.copy(status = st) } },
                onToggleAutoAccept = { v -> engine.store.updateSettings { it.copy(autoAcceptFavorites = v) } },
                onToggleDiscovery = { v -> engine.store.updateSettings { it.copy(discoveryEnabled = v) } },
                onToggleSound = { v -> engine.store.updateSettings { it.copy(soundEnabled = v) } },
                onToggleBackgroundService = onToggleBackgroundService,
                onUnblockPeer = { pid ->
                    engine.store.updateSettings { s -> s.copy(blockedPeers = s.blockedPeers - pid) }
                },
                onRescan = { engine.rescanNetwork() }
            )
        }

        val imgPath = lightboxImagePath
        if (imgPath != null) {
            val bmp = remember(imgPath) { XentMedia.loadBitmapThumbnail(imgPath, 1600) }
            Dialog(onDismissRequest = { lightboxImagePath = null }) {
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Preview",
                                modifier = Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text("Unable to preview image")
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onShareReceivedFile(imgPath) }) { Text("Share") }
                            OutlinedButton(onClick = { onOpenReceivedFile(imgPath) }) { Text("Open Externally") }
                            TextButton(onClick = { lightboxImagePath = null }) { Text("Close") }
                        }
                    }
                }
            }
        }

        val sharedTxt = sharedTextPrompt
        if (sharedTxt != null) {
            val onlineList = peers.filter { it.online && !settings.blockedPeers.contains(it.deviceId) }
            AlertDialog(
                onDismissRequest = { sharedTextPrompt = null },
                title = { Text("Send Shared Text") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(sharedTxt, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        if (onlineList.isEmpty()) {
                            Text("No online peers available right now.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            onlineList.forEach { p ->
                                OutlinedButton(
                                    onClick = {
                                        engine.sendMessage(p.deviceId, sharedTxt)
                                        activePeerId = p.deviceId
                                        sharedTextPrompt = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Send to ${displayPeerName(p.deviceId, p.alias, settings)}") }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { sharedTextPrompt = null }) { Text("Cancel") }
                }
            )
        }
    }
}

private fun displayPeerName(peerId: String, fallback: String, settings: XentSettings): String =
    settings.peerNicknames[peerId]?.takeIf { it.isNotBlank() } ?: fallback

private fun peerAvatarColor(alias: String): Color {
    val palette = listOf(
        Color(0xFF10A37F),
        Color(0xFF635BDB),
        Color(0xFFD85A30),
        Color(0xFF378ADD),
        Color(0xFFD4537E),
        Color(0xFFEF9F27),
        Color(0xFF0984E3)
    )
    var sum = 0
    for (ch in alias) sum += ch.code
    return palette[sum % palette.size]
}

private fun initialsOf(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
        .ifEmpty { "X" }

private fun statusDotColor(status: String, online: Boolean): Color {
    if (!online || status == "offline") return Color(0xFF9CA3AF)
    return when (status.lowercase()) {
        "busy" -> XentColors.BusyRed
        "away" -> XentColors.AwayAmber
        else -> XentColors.OnlineGreen
    }
}

private fun formatPresenceLabel(status: String): String = when (status.lowercase()) {
    "busy" -> "Busy"
    "away" -> "Away"
    "offline" -> "Offline"
    else -> "Available"
}

private fun formatTimeAgoMs(epochMs: Long): String {
    if (epochMs <= 0L) return "Unknown"
    val diffSecs = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSecs < 10L -> "Just now"
        diffSecs < 60L -> "${diffSecs}s ago"
        diffSecs < 3600L -> "${diffSecs / 60L}m ago"
        diffSecs < 86_400L -> "${diffSecs / 3600L}h ago"
        else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(epochMs))
    }
}

@Composable
private fun PeerAvatarBadge(
    alias: String,
    displayName: String,
    status: String,
    online: Boolean,
    sizeDp: Int = 38,
    ringColor: Color = MaterialTheme.colorScheme.background
) {
    Box(modifier = Modifier.size(sizeDp.dp)) {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(peerAvatarColor(alias)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsOf(displayName),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = (sizeDp * 0.36f).sp
            )
        }
        Box(
            modifier = Modifier
                .size(11.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(ringColor)
                .padding(1.5.dp)
                .clip(CircleShape)
                .background(statusDotColor(status, online))
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DevicesHomeScreen(
    peers: List<PeerInfo>,
    messages: List<ChatMessage>,
    settings: XentSettings,
    onOpenChat: (String) -> Unit,
    onSendFilesToPeer: (String) -> Unit,
    onRenamePeer: (String, String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleBlocked: (String) -> Unit,
    onDeletePeer: (String) -> Unit,
    onRescan: () -> Unit,
    onConnectIp: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var menuPeerId by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var pendingDeletePeer by remember { mutableStateOf<Pair<String, String>?>(null) }

    val peersById = remember(peers) { peers.associateBy { it.deviceId } }
    val allIds = remember(peers, messages, settings.blockedPeers) {
        (peers.map { it.deviceId } + messages.map { it.threadPeerId })
            .distinct()
            .filter { it.isNotBlank() && !settings.blockedPeers.contains(it) }
    }

    val entries = remember(allIds, peersById, messages, settings, search) {
        val q = search.trim()
        allIds.map { id ->
            val peer = peersById[id]
            val lastMsg = messages.lastOrNull { it.threadPeerId == id }
            val fallbackAlias = peer?.alias ?: lastMsg?.let { if (it.isIncoming) it.senderName else it.receiverName } ?: "Device"
            val name = displayPeerName(id, fallbackAlias, settings)
            val unread = messages.count { it.threadPeerId == id && it.isIncoming && !it.isRead }
            val online = peer?.online == true
            val fav = settings.favoritePeers.contains(id)
            val lastSeenMs = peer?.lastSeenMs ?: lastMsg?.createdAt ?: 0L
            Triple(id, Triple(peer, name, unread), Triple(online, fav, lastSeenMs))
        }.filter { (id, info, _) ->
            if (q.isEmpty()) true
            else {
                val (peer, name, _) = info
                name.contains(q, true) ||
                    (peer?.alias?.contains(q, true) == true) ||
                    (peer?.ip?.contains(q, true) == true) ||
                    id.contains(q, true)
            }
        }.sortedWith(
            compareByDescending<Triple<String, Triple<PeerInfo?, String, Int>, Triple<Boolean, Boolean, Long>>> { it.third.first }
                .thenByDescending { it.third.second }
                .thenByDescending { it.third.third }
                .thenBy { it.second.second.lowercase() }
        )
    }

    val onlineCount = remember(peers, settings.blockedPeers) {
        peers.count { it.online && !settings.blockedPeers.contains(it.deviceId) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (onlineCount > 0) "DEVICES · $onlineCount ONLINE" else "DEVICES",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRescan, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Rescan devices", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onConnectIp, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Connect by IP", modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search devices...", fontSize = 13.5.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Devices,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("No devices found", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Ensure both devices are on the same Wi-Fi/LAN or tap + to connect by IP.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRescan) { Text("Rescan") }
                        Button(onClick = onConnectIp) { Text("Connect IP") }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                items(entries, key = { it.first }) { (peerId, info, state) ->
                    val (peer, name, unread) = info
                    val (online, isFav, lastSeenMs) = state
                    val rawAlias = peer?.alias ?: name
                    val statusSub = if (online) {
                        peer?.statusMessage?.takeIf { it.isNotBlank() } ?: formatPresenceLabel(peer?.status ?: "available")
                    } else {
                        "Offline · ${formatTimeAgoMs(lastSeenMs)}"
                    }

                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = { onOpenChat(peerId) },
                                    onLongClick = { menuPeerId = peerId }
                                )
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PeerAvatarBadge(
                                alias = rawAlias,
                                displayName = name,
                                status = peer?.status ?: "offline",
                                online = online,
                                sizeDp = 38
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusSub,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (unread > 0) {
                                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                    Text("$unread")
                                }
                                Spacer(Modifier.width(6.dp))
                            }
                            IconButton(
                                onClick = { onToggleFavorite(peerId) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = if (isFav) "Remove Favorite" else "Mark Favorite",
                                    tint = if (isFav) XentColors.AwayAmber else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuPeerId == peerId,
                            onDismissRequest = { menuPeerId = null }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Open Chat") },
                                leadingIcon = { Icon(Icons.Default.ChatBubbleOutline, null) },
                                onClick = {
                                    menuPeerId = null
                                    onOpenChat(peerId)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Send Files") },
                                leadingIcon = { Icon(Icons.Default.UploadFile, null) },
                                onClick = {
                                    menuPeerId = null
                                    onSendFilesToPeer(peerId)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Set Nickname") },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = {
                                    menuPeerId = null
                                    renameDraft = settings.peerNicknames[peerId] ?: rawAlias
                                    renameTarget = peerId to rawAlias
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (isFav) "Remove Favorite" else "Mark Favorite") },
                                leadingIcon = { Icon(if (isFav) Icons.Default.Star else Icons.Default.StarBorder, null) },
                                onClick = {
                                    menuPeerId = null
                                    onToggleFavorite(peerId)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Block") },
                                leadingIcon = { Icon(Icons.Default.Block, null) },
                                onClick = {
                                    menuPeerId = null
                                    onToggleBlocked(peerId)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Device", color = XentColors.BusyRed) },
                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = XentColors.BusyRed) },
                                onClick = {
                                    menuPeerId = null
                                    pendingDeletePeer = peerId to name
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (renameTarget != null) {
        val (targetId, _) = renameTarget!!
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Set Nickname") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Local device nickname (blank resets)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenamePeer(targetId, renameDraft)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (pendingDeletePeer != null) {
        val (delId, delName) = pendingDeletePeer!!
        DeleteDeviceConfirmDialog(
            deviceName = delName,
            onConfirm = {
                onDeletePeer(delId)
                pendingDeletePeer = null
            },
            onDismiss = { pendingDeletePeer = null }
        )
    }
}

private sealed class ChatTimelineEntry(val key: String, val createdAt: Long) {
    class Msg(val msg: ChatMessage) : ChatTimelineEntry("m_${msg.id}", msg.createdAt)
    class Tx(val tx: TransferItem) : ChatTimelineEntry("t_${tx.transferId}", tx.createdAt)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ChatThreadScreen(
    peerId: String,
    peer: PeerInfo?,
    settings: XentSettings,
    messages: List<ChatMessage>,
    transfers: List<TransferItem>,
    isTyping: Boolean,
    onBack: () -> Unit,
    onSendMessage: (String, String?) -> Unit,
    onTyping: () -> Unit,
    onMarkRead: () -> Unit,
    onRetryMessage: (ChatMessage) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onReaction: (String, String) -> Unit,
    onPickFilesForPeer: () -> Unit,
    onPauseTransfer: (String) -> Unit,
    onResumeTransfer: (String) -> Unit,
    onCancelTransfer: (String) -> Unit,
    onAcceptTransfer: (String) -> Unit,
    onDeclineTransfer: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onShareFile: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onRenamePeer: (String) -> Unit,
    onClearChat: () -> Unit,
    onDeletePeer: () -> Unit,
    onOpenUrl: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var quoteText by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var overflowOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var clearConfirmOpen by remember { mutableStateOf(false) }
    var deletePeerConfirmOpen by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val timeline = remember(messages, transfers, searchQuery) {
        val q = searchQuery.trim()
        val msgEntries = messages
            .filter { q.isBlank() || it.content.contains(q, ignoreCase = true) }
            .map { ChatTimelineEntry.Msg(it) }
        val txEntries = transfers
            .filter { q.isBlank() || it.fileName.contains(q, ignoreCase = true) }
            .map { ChatTimelineEntry.Tx(it) }
        (msgEntries + txEntries).sortedBy { it.createdAt }
    }

    LaunchedEffect(timeline.size) {
        onMarkRead()
        if (timeline.isNotEmpty()) {
            listState.animateScrollToItem(timeline.size - 1)
        }
    }

    val fallbackName = peer?.alias ?: messages.lastOrNull()?.let { if (it.isIncoming) it.senderName else it.receiverName } ?: "Device"
    val displayName = displayPeerName(peerId, fallbackName, settings)
    val isFav = settings.favoritePeers.contains(peerId)

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            title = {
                Column {
                    Text(displayName, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text(
                        text = when {
                            isTyping -> "typing..."
                            peer?.online == true -> "Online • ${peer.ip}:${peer.port}"
                            else -> "Offline • queued messages deliver when back"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTyping || peer?.online == true) XentColors.OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            actions = {
                IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) searchQuery = "" }) {
                    Icon(Icons.Default.Search, contentDescription = "Search messages")
                }
                IconButton(onClick = onPickFilesForPeer) {
                    Icon(Icons.Default.AttachFile, contentDescription = "Send files")
                }
                Box {
                    IconButton(onClick = { overflowOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isFav) "Remove Favorite" else "Add to Favorites") },
                            leadingIcon = { Icon(if (isFav) Icons.Default.Star else Icons.Default.StarBorder, null) },
                            onClick = {
                                overflowOpen = false
                                onToggleFavorite()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Rename Device") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = {
                                overflowOpen = false
                                renameDraft = settings.peerNicknames[peerId] ?: fallbackName
                                renameOpen = true
                            }
                        )
                        if (peer != null && peer.ip.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("Copy IP (${peer.ip}:${peer.port})") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                onClick = {
                                    overflowOpen = false
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Peer IP", "${peer.ip}:${peer.port}"))
                                    Toast.makeText(context, "IP copied", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Clear Chat History") },
                            leadingIcon = { Icon(Icons.Default.Delete, null) },
                            onClick = {
                                overflowOpen = false
                                clearConfirmOpen = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete Device", color = XentColors.BusyRed) },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = XentColors.BusyRed) },
                            onClick = {
                                overflowOpen = false
                                deletePeerConfirmOpen = true
                            }
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
        )

        if (searchOpen) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search in conversation...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                }
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(timeline.size, key = { timeline[it].key }) { idx ->
                val entry = timeline[idx]
                val curDate = XentFormat.formatDateHeader(entry.createdAt)
                val prevDate = if (idx > 0) XentFormat.formatDateHeader(timeline[idx - 1].createdAt) else ""
                if (curDate != prevDate) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = curDate,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                if (entry is ChatTimelineEntry.Tx) {
                    val t = entry.tx
                    val align = if (t.isIncoming) Alignment.Start else Alignment.End
                    val previewPath = t.filePath?.takeIf {
                        (t.status == TransferStatus.COMPLETED || !t.isIncoming) && XentMedia.isImageFile(t.fileName)
                    }
                    val thumb = remember(previewPath) { previewPath?.let { XentMedia.loadBitmapThumbnail(it, 480) } }

                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (thumb != null && previewPath != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = t.fileName,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onOpenFile(previewPath) },
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                Text(t.fileName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = buildString {
                                        append(if (t.isIncoming) "Incoming" else "Outgoing")
                                        append(" • ${XentFormat.formatBytes(t.transferredBytes)} / ${XentFormat.formatBytes(t.fileSize)}")
                                        if (t.speedMbps > 0.05 && t.status == TransferStatus.TRANSFERRING) {
                                            append(" • %.1f MB/s".format(t.speedMbps))
                                            val eta = XentFormat.formatEta(t.transferredBytes, t.fileSize, t.speedMbps)
                                            if (eta.isNotEmpty()) append(" • $eta")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (t.status == TransferStatus.TRANSFERRING || t.status == TransferStatus.PAUSED) {
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(progress = { t.progressFraction }, modifier = Modifier.fillMaxWidth())
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = t.status.name,
                                        fontSize = 11.sp,
                                        color = if (t.status == TransferStatus.COMPLETED) XentColors.OnlineGreen else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (t.isIncoming && t.status == TransferStatus.PENDING) {
                                        TextButton(onClick = { onAcceptTransfer(t.transferId) }) { Text("Accept") }
                                        TextButton(onClick = { onDeclineTransfer(t.transferId) }) { Text("Decline") }
                                    } else if (t.status == TransferStatus.TRANSFERRING) {
                                        TextButton(onClick = { onPauseTransfer(t.transferId) }) { Text("Pause") }
                                        TextButton(onClick = { onCancelTransfer(t.transferId) }) { Text("Cancel") }
                                    } else if (t.status == TransferStatus.PAUSED) {
                                        TextButton(onClick = { onResumeTransfer(t.transferId) }) { Text("Resume") }
                                        TextButton(onClick = { onCancelTransfer(t.transferId) }) { Text("Cancel") }
                                    } else if (t.isIncoming && t.status == TransferStatus.COMPLETED && !t.filePath.isNullOrBlank()) {
                                        TextButton(onClick = { onShareFile(t.filePath) }) { Text("Share") }
                                        TextButton(onClick = { onOpenFile(t.filePath) }) { Text("Open") }
                                    }
                                }
                            }
                        }
                    }
                    return@items
                }
                val msg = (entry as ChatTimelineEntry.Msg).msg
                val align = if (msg.isIncoming) Alignment.Start else Alignment.End
                val bg = if (msg.isIncoming) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary
                val fg = if (msg.isIncoming) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary

                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
                    Box {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .combinedClickable(
                                    onClick = { },
                                    onLongClick = { menuMessage = msg }
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            if (!msg.quote.isNullOrBlank()) {
                                Text(
                                    text = msg.quote,
                                    fontSize = 11.sp,
                                    color = fg.copy(alpha = 0.8f),
                                    modifier = Modifier
                                        .padding(bottom = 4.dp)
                                        .background(Color.Black.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                                        .padding(6.dp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val linkColor = if (msg.isDeleted) fg.copy(alpha = 0.65f) else fg
                            val urlRegex = remember { Regex("""((?:https?://|www\.)[^\s<>"']+)""", RegexOption.IGNORE_CASE) }
                            val annotated = remember(msg.content, msg.isDeleted, linkColor) {
                                buildAnnotatedString {
                                    if (msg.isDeleted) {
                                        append(msg.content)
                                    } else {
                                        var cursor = 0
                                        for (m in urlRegex.findAll(msg.content)) {
                                            if (m.range.first > cursor) {
                                                append(msg.content.substring(cursor, m.range.first))
                                            }
                                            val raw = m.value
                                            val clean = raw.trimEnd('.', ',', '!', '?', ';', ':', ')', ']', '}', '\'', '"')
                                            val trailing = raw.substring(clean.length)
                                            val norm = if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) clean else "https://$clean"
                                            pushStringAnnotation(tag = "URL", annotation = norm)
                                            withStyle(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium)) {
                                                append(clean)
                                            }
                                            pop()
                                            if (trailing.isNotEmpty()) append(trailing)
                                            cursor = m.range.last + 1
                                        }
                                        if (cursor < msg.content.length) append(msg.content.substring(cursor))
                                    }
                                }
                            }
                            var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                            Text(
                                text = annotated,
                                color = linkColor,
                                fontStyle = if (msg.isDeleted) FontStyle.Italic else FontStyle.Normal,
                                fontSize = 15.sp,
                                onTextLayout = { layoutResult = it },
                                modifier = Modifier.pointerInput(msg.id, msg.content) {
                                    detectTapGestures(
                                        onLongPress = { menuMessage = msg },
                                        onTap = { pos ->
                                            val layout = layoutResult ?: return@detectTapGestures
                                            val offset = layout.getOffsetForPosition(pos)
                                            annotated.getStringAnnotations("URL", offset, offset)
                                                .firstOrNull()?.let { ann -> onOpenUrl(ann.item) }
                                        }
                                    )
                                }
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = buildString {
                                        append(XentFormat.formatTime(msg.createdAt))
                                        if (msg.isEdited && !msg.isDeleted) append(" (edited)")
                                        if (!msg.isIncoming) {
                                            append(" • ")
                                            append(
                                                when {
                                                    msg.status.startsWith("Read") -> "Read"
                                                    msg.status.startsWith("Delivered") -> "Delivered"
                                                    else -> msg.status
                                                }
                                            )
                                        }
                                    },
                                    fontSize = 10.sp,
                                    color = fg.copy(alpha = 0.72f)
                                )
                                if (!msg.isIncoming && msg.status.startsWith("Read")) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.DoneAll, contentDescription = "Read", modifier = Modifier.size(12.dp), tint = fg)
                                } else if (!msg.isIncoming && msg.status.startsWith("Delivered")) {
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Default.Check, contentDescription = "Delivered", modifier = Modifier.size(12.dp), tint = fg.copy(alpha = 0.8f))
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = menuMessage?.id == msg.id,
                            onDismissRequest = { menuMessage = null }
                        ) {
                            if (!msg.isDeleted) {
                                DropdownMenuItem(
                                    text = { Text("Reply") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, null) },
                                    onClick = {
                                        quoteText = "${msg.senderName}: ${msg.content.take(80)}"
                                        menuMessage = null
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy") },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Message", msg.content))
                                        menuMessage = null
                                    }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    listOf("👍", "❤️", "🔥", "😂", "🎉").forEach { emoji ->
                                        Text(
                                            text = emoji,
                                            fontSize = 18.sp,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    onReaction(msg.id, emoji)
                                                    menuMessage = null
                                                }
                                                .padding(4.dp)
                                        )
                                    }
                                }
                                if (!msg.isIncoming) {
                                    DropdownMenuItem(
                                        text = { Text("Edit") },
                                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                                        onClick = {
                                            editingMessage = msg
                                            editDraft = msg.content
                                            menuMessage = null
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                                        onClick = {
                                            onDeleteMessage(msg.id)
                                            menuMessage = null
                                        }
                                    )
                                    if (msg.status == "Failed" || msg.status == "Queued") {
                                        DropdownMenuItem(
                                            text = { Text("Retry") },
                                            leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                            onClick = {
                                                onRetryMessage(msg)
                                                menuMessage = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (msg.reactions.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 3.dp)) {
                            msg.reactions.forEach { (emoji, users) ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { onReaction(msg.id, emoji) }
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("$emoji ${users.size}", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (quoteText != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = quoteText!!,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall
                )
                IconButton(onClick = { quoteText = null }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPickFilesForPeer) {
                Icon(Icons.Default.AttachFile, contentDescription = "Attach files")
            }
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    onTyping()
                },
                placeholder = { Text("Message $displayName") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
                shape = RoundedCornerShape(22.dp)
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSendMessage(draft, quoteText)
                        draft = ""
                        quoteText = null
                    }
                },
                enabled = draft.isNotBlank()
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text("Rename Device") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    placeholder = { Text("Custom local nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenamePeer(renameDraft)
                    renameOpen = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) { Text("Cancel") }
            }
        )
    }

    if (clearConfirmOpen) {
        AlertDialog(
            onDismissRequest = { clearConfirmOpen = false },
            title = { Text("Clear Chat History") },
            text = { Text("Delete all local messages with $displayName?") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearChat()
                        clearConfirmOpen = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = XentColors.BusyRed)
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirmOpen = false }) { Text("Cancel") }
            }
        )
    }

    if (deletePeerConfirmOpen) {
        DeleteDeviceConfirmDialog(
            deviceName = displayName,
            onConfirm = {
                deletePeerConfirmOpen = false
                onDeletePeer()
            },
            onDismiss = { deletePeerConfirmOpen = false }
        )
    }

    if (editingMessage != null) {
        val target = editingMessage!!
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (editDraft.isNotBlank()) {
                        onEditMessage(target.id, editDraft)
                    }
                    editingMessage = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DeleteDeviceConfirmDialog(
    deviceName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Device") },
        text = { Text("Delete $deviceName from Devices and remove all chat and transfer history with it?") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = XentColors.BusyRed)
            ) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SendFilesScreen(
    peers: List<PeerInfo>,
    settings: XentSettings,
    queuedFiles: List<QueuedUploadSource>,
    selectedPeerId: String?,
    onSelectPeer: (String) -> Unit,
    onPickFiles: () -> Unit,
    onRemoveFile: (String) -> Unit,
    onSendAll: (String) -> Unit
) {
    val onlinePeers = peers.filter { it.online && !settings.blockedPeers.contains(it.deviceId) }
    val effectiveRecipient = selectedPeerId?.takeIf { id -> onlinePeers.any { it.deviceId == id } }
        ?: onlinePeers.firstOrNull()?.deviceId

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedButton(
            onClick = onPickFiles,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.AttachFile, null)
            Spacer(Modifier.width(8.dp))
            Text("Select Files to Send")
        }

        Spacer(Modifier.height(16.dp))
        Text("Recipient Device", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        if (onlinePeers.isEmpty()) {
            Text(
                "No online peers available right now. Open Nearby to discover or add by IP.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            LazyColumn(modifier = Modifier.height(120.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(onlinePeers, key = { it.deviceId }) { peer ->
                    val selected = peer.deviceId == effectiveRecipient
                    val name = displayPeerName(peer.deviceId, peer.alias, settings)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectPeer(peer.deviceId) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(peer.ip, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Selected Files (${queuedFiles.size})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(queuedFiles, key = { it.id }) { file ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(XentFormat.formatBytes(file.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onRemoveFile(file.id) }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove")
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { effectiveRecipient?.let(onSendAll) },
            enabled = effectiveRecipient != null && queuedFiles.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("Send ${queuedFiles.size} File${if (queuedFiles.size == 1) "" else "s"}")
        }
    }
}

@Composable
private fun ConnectByIpDialog(
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit
) {
    var ipInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect by IP") },
        text = {
            Column {
                Text("Enter peer IPv4 address (e.g. 192.168.1.42 or 192.168.1.42:53317):")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ipInput,
                    onValueChange = { ipInput = it },
                    placeholder = { Text("192.168.1.42") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { if (ipInput.isNotBlank()) onConnect(ipInput) }) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SettingsDialog(
    settings: XentSettings,
    peers: List<PeerInfo>,
    boundPort: Int,
    downloadPath: String,
    fingerprint: String,
    onDismiss: () -> Unit,
    onSaveAlias: (String) -> Unit,
    onSetTheme: (String) -> Unit,
    onSetStatus: (String) -> Unit,
    onToggleAutoAccept: (Boolean) -> Unit,
    onToggleDiscovery: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onUnblockPeer: (String) -> Unit,
    onRescan: () -> Unit
) {
    var aliasDraft by remember { mutableStateOf(settings.alias) }
    var updateInfo by remember { mutableStateOf<AndroidUpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf("") }
    var checkingUpdates by remember { mutableStateOf(false) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var downloadedApk by remember { mutableStateOf<java.io.File?>(null) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xent Settings") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_xent_logo),
                            contentDescription = "Xent",
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Xent v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold)
                            Text("LAN messenger & file sharing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Software Update", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            if (updateStatus.isNotBlank()) {
                                Text(updateStatus, style = MaterialTheme.typography.bodySmall)
                            }
                            if (downloadingUpdate) {
                                LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth())
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = !checkingUpdates && !downloadingUpdate,
                                    onClick = {
                                        checkingUpdates = true
                                        updateStatus = "Checking GitHub releases..."
                                        scope.launch {
                                            val res = XentUpdater.checkForUpdates(BuildConfig.VERSION_NAME)
                                            checkingUpdates = false
                                            if (res.isSuccess) {
                                                val info = res.getOrThrow()
                                                updateInfo = info
                                                updateStatus = if (info.hasUpdate) {
                                                    "New version v${info.latestVersion} available!"
                                                } else {
                                                    "You are on the latest version (v${info.currentVersion})."
                                                }
                                            } else {
                                                updateStatus = "Update check failed: ${res.exceptionOrNull()?.message}"
                                            }
                                        }
                                    }
                                ) { Text(if (checkingUpdates) "Checking..." else "Check Updates") }

                                val readyApk = downloadedApk
                                val dlUrl = updateInfo?.downloadUrl
                                if (readyApk != null) {
                                    Button(onClick = {
                                        val msg = XentUpdater.launchApkInstaller(ctx, readyApk)
                                        if (msg != null) updateStatus = msg
                                    }) { Text("Install") }
                                } else if (updateInfo?.hasUpdate == true && !dlUrl.isNullOrBlank()) {
                                    Button(
                                        enabled = !downloadingUpdate,
                                        onClick = {
                                            downloadingUpdate = true
                                            downloadProgress = 0f
                                            updateStatus = "Downloading ${updateInfo?.apkName ?: "update.apk"}..."
                                            scope.launch {
                                                val dlRes = XentUpdater.downloadApk(ctx, dlUrl) { p -> downloadProgress = p }
                                                downloadingUpdate = false
                                                if (dlRes.isSuccess) {
                                                    val f = dlRes.getOrThrow()
                                                    downloadedApk = f
                                                    val msg = XentUpdater.launchApkInstaller(ctx, f)
                                                    updateStatus = msg ?: "Installer launched for v${updateInfo?.latestVersion}."
                                                } else {
                                                    updateStatus = "Download failed: ${dlRes.exceptionOrNull()?.message}"
                                                }
                                            }
                                        }
                                    ) { Text("Download & Update") }
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = aliasDraft,
                        onValueChange = { aliasDraft = it },
                        label = { Text("Device Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { if (aliasDraft.isNotBlank()) onSaveAlias(aliasDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Text("Update Name") }
                }
                item {
                    Text("Availability", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("available", "busy", "away", "offline").forEach { st ->
                            FilterChip(
                                selected = settings.status == st,
                                onClick = { onSetStatus(st) },
                                label = { Text(st.replaceFirstChar { it.uppercase() }, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                item {
                    Text("Theme", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("light" to "Light", "dark" to "Dark", "system" to "System").forEach { (k, lbl) ->
                            FilterChip(
                                selected = settings.theme == k,
                                onClick = { onSetTheme(k) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-accept Favorites", modifier = Modifier.weight(1f))
                        Switch(checked = settings.autoAcceptFavorites, onCheckedChange = onToggleAutoAccept)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("LAN Auto-Discovery", modifier = Modifier.weight(1f))
                        Switch(checked = settings.discoveryEnabled, onCheckedChange = onToggleDiscovery)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Notifications", modifier = Modifier.weight(1f))
                        Switch(checked = settings.soundEnabled, onCheckedChange = onToggleSound)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Keep active in background", modifier = Modifier.weight(1f))
                        Switch(checked = settings.backgroundService, onCheckedChange = onToggleBackgroundService)
                    }
                }
                if (settings.blockedPeers.isNotEmpty()) {
                    item {
                        Text("Blocked Devices", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        settings.blockedPeers.forEach { bid ->
                            val bName = displayPeerName(
                                bid,
                                peers.firstOrNull { it.deviceId == bid }?.alias ?: bid.take(8),
                                settings
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(bName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onUnblockPeer(bid) }) { Text("Unblock") }
                            }
                        }
                    }
                }
                item {
                    val localIps = remember { XentMedia.getLocalIpv4Addresses() }
                    Text("Network & Device Identity", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                    Text("ID: ${settings.deviceId}", style = MaterialTheme.typography.labelSmall)
                    Text("HTTPS Port: $boundPort", style = MaterialTheme.typography.labelSmall)
                    if (localIps.isNotEmpty()) {
                        Text("LAN IPs: ${localIps.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text("TLS SHA-256: ${fingerprint.take(24)}...", style = MaterialTheme.typography.labelSmall)
                    Text("Public Downloads: Downloads/Xent", style = MaterialTheme.typography.labelSmall)
                    Text("Private Cache: $downloadPath", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = {
                        onRescan()
                        Toast.makeText(ctx, "Scanning LAN subnets...", Toast.LENGTH_SHORT).show()
                    }) { Text("Rescan LAN Subnets") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
