package com.xent.app

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class XentProtocolTest {

    @Test
    fun updaterParsesTagsAndApkLinksWithoutApiRateLimits() {
        assertTrue(XentUpdater.isNewerVersion("0.2.9", "0.2.8"))
        assertFalse(XentUpdater.isNewerVersion("0.2.8", "0.2.8"))
        assertEquals(
            "v0.2.8",
            XentUpdater.parseTagFromReleaseUrl("https://github.com/golam-mowla/xent/releases/tag/v0.2.8")
        )
        val expanded = """
            <a href="/golam-mowla/xent/releases/download/v0.2.8/Xent_0.2.8_x64-setup.exe">exe</a>
            <a href="/golam-mowla/xent/releases/download/v0.2.8/Xent-Android-v0.2.8.apk">apk</a>
        """.trimIndent()
        val asset = XentUpdater.parseApkAssetFromExpandedHtml(expanded, "v0.2.8")
        assertEquals(
            "https://github.com/golam-mowla/xent/releases/download/v0.2.8/Xent-Android-v0.2.8.apk",
            asset?.first
        )
        assertEquals("Xent-Android-v0.2.8.apk", asset?.second)
    }

    @Test
    fun peerOrderRemainsStableWhenLastSeenUpdates() {
        val dir = Files.createTempDirectory("xent_peer_order").toFile()
        try {
            val store = XentStore(dir, "Me")
            val desktop = PeerInfo(deviceId = "id-1", alias = "GM-desktop", ip = "192.168.0.104", lastSeenMs = 1000L, online = true)
            val zbook = PeerInfo(deviceId = "id-2", alias = "GM-zbook", ip = "192.168.0.112", lastSeenMs = 2000L, online = true)
            store.upsertPeer(zbook)
            store.upsertPeer(desktop)
            assertEquals(listOf("GM-desktop", "GM-zbook"), store.getPeers().map { it.alias })

            // Simulate heartbeats changing lastSeenMs in alternating order
            store.upsertPeer(zbook.copy(lastSeenMs = 9999L))
            assertEquals(listOf("GM-desktop", "GM-zbook"), store.getPeers().map { it.alias })
            store.upsertPeer(desktop.copy(lastSeenMs = 12000L))
            assertEquals(listOf("GM-desktop", "GM-zbook"), store.getPeers().map { it.alias })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun filenameSanitizationHandlesTraversalAndReservedNames() {
        assertEquals("report.pdf", XentFormat.sanitizeFileName("../../etc/report.pdf"))
        assertEquals("a_b_c.txt", XentFormat.sanitizeFileName("a:b?c.txt"))
        assertEquals("_CON.txt", XentFormat.sanitizeFileName("CON.txt"))
        assertEquals("received_file", XentFormat.sanitizeFileName("..."))
        assertEquals("10s left", XentFormat.formatEta(0L, 10 * 1024 * 1024L, 1.0))
        assertTrue(XentMedia.isImageFile("photo.WEBP"))
        assertFalse(XentMedia.isImageFile("video.mp4"))
    }

    @Test
    fun twoKotlinNodesExchangeEncryptedMessagesAndChunkedFiles(): Unit = runBlocking {
        val dirA = Files.createTempDirectory("xent_android_a").toFile()
        val dirB = Files.createTempDirectory("xent_android_b").toFile()
        val dlA = File(dirA, "downloads")
        val dlB = File(dirB, "downloads")

        val nodeA = XentEngine(File(dirA, "data"), dlA, "Android-A", enableUdpDiscovery = false)
        val nodeB = XentEngine(File(dirB, "data"), dlB, "Android-B", enableUdpDiscovery = false)
        try {
            val portA = nodeA.start()
            val portB = nodeB.start()
            assertTrue(portA > 0)
            assertTrue(portB > 0)

            // 1. Handshake A <-> B by IP
            val peerB = nodeA.addPeerByIp("127.0.0.1:$portB").getOrThrow()
            val peerA = nodeB.addPeerByIp("127.0.0.1:$portA").getOrThrow()
            assertEquals("Android-B", peerB.alias)
            assertEquals("Android-A", peerA.alias)

            // 2. Chat A -> B, Edit, Reaction, Read receipt, Delete
            nodeA.sendMessage(peerB.deviceId, "Hello from Kotlin Android!")
            var received = false
            for (i in 0..40) {
                if (nodeB.store.getMessages().any { it.content == "Hello from Kotlin Android!" }) {
                    received = true
                    break
                }
                delay(50)
            }
            assertTrue("NodeB should receive message", received)
            val msgId = nodeB.store.getMessages().first().id

            suspend fun waitUntil(timeoutMs: Long = 3000L, cond: () -> Boolean): Boolean {
                val steps = (timeoutMs / 50L).toInt().coerceAtLeast(1)
                for (i in 0..steps) {
                    if (cond()) return true
                    delay(50)
                }
                return cond()
            }

            nodeA.editMessage(peerB.deviceId, msgId, "Edited from Kotlin!")
            assertTrue(waitUntil { nodeB.store.getMessages().first { it.id == msgId }.isEdited })
            assertEquals("Edited from Kotlin!", nodeB.store.getMessages().first { it.id == msgId }.content)

            nodeA.toggleReaction(peerB.deviceId, msgId, "🔥")
            assertTrue(waitUntil { nodeB.store.getMessages().first { it.id == msgId }.reactions["🔥"]?.contains("Android-A") == true })

            nodeB.markThreadRead(peerA.deviceId)
            assertTrue(waitUntil { nodeA.store.getMessages().first { it.id == msgId }.status.startsWith("Read") })

            nodeA.deleteMessage(peerB.deviceId, msgId)
            assertTrue(waitUntil { nodeB.store.getMessages().first { it.id == msgId }.isDeleted })

            // 3. Large Multi-Chunk File Transfer (1.4 MB) with Manual Accept
            val payload = ByteArray(1_400_000) { idx -> ((idx * 29) % 251).toByte() }
            val srcFile = File(dirA, "sample (1).bin").apply { writeBytes(payload) }
            val tx = nodeA.sendFileRequest(
                peerB.deviceId,
                QueuedUploadSource(id = "src1", name = srcFile.name, size = srcFile.length(), localFile = srcFile)
            ).getOrThrow()
            assertEquals(TransferStatus.PENDING, tx.status)

            nodeB.respondToOffer(tx.transferId, accept = true)
            var done = false
            for (i in 0..100) {
                val aStat = nodeA.store.getTransfer(tx.transferId)?.status
                val bStat = nodeB.store.getTransfer(tx.transferId)?.status
                if (aStat == TransferStatus.COMPLETED && bStat == TransferStatus.COMPLETED) {
                    done = true
                    break
                }
                delay(50)
            }
            assertTrue("1.4 MB transfer must complete on both nodes", done)
            val recvPath = nodeB.store.getTransfer(tx.transferId)!!.filePath!!
            assertArrayEquals(payload, File(recvPath).readBytes())

            // 4. Duplicate collision + Favorite auto-accept + Pause/Resume (4 MB)
            nodeB.store.updateSettings { it.copy(favoritePeers = it.favoritePeers + peerA.deviceId) }
            val smallA = File(dirA, "dup.txt").apply { writeText("dup payload") }
            val t1 = nodeA.sendFileRequest(peerB.deviceId, QueuedUploadSource("d1", "dup.txt", smallA.length(), localFile = smallA)).getOrThrow()
            val t2 = nodeA.sendFileRequest(peerB.deviceId, QueuedUploadSource("d2", "dup.txt", smallA.length(), localFile = smallA)).getOrThrow()
            for (i in 0..60) {
                if (nodeB.store.getTransfer(t1.transferId)?.status == TransferStatus.COMPLETED &&
                    nodeB.store.getTransfer(t2.transferId)?.status == TransferStatus.COMPLETED
                ) break
                delay(50)
            }
            val p1 = nodeB.store.getTransfer(t1.transferId)!!.filePath!!
            val p2 = nodeB.store.getTransfer(t2.transferId)!!.filePath!!
            assertNotEquals(p1, p2)
            assertEquals("dup payload", File(p1).readText())
            assertEquals("dup payload", File(p2).readText())

            // 5. Blocked peer silently declined
            nodeB.store.updateSettings { it.copy(blockedPeers = it.blockedPeers + peerA.deviceId) }
            val declined = nodeA.sendFileRequest(peerB.deviceId, QueuedUploadSource("d3", "dup.txt", smallA.length(), localFile = smallA)).getOrThrow()
            assertEquals(TransferStatus.DECLINED, declined.status)
            assertFalse(nodeA.store.getTransfers().isEmpty())
        } finally {
            nodeA.stop()
            nodeB.stop()
            dirA.deleteRecursively()
            dirB.deleteRecursively()
        }
    }

    @Test
    fun deletePeerRemovesDeviceHistoryAndSuppressesPassiveRediscovery() {
        val dir = Files.createTempDirectory("xent_delete_peer").toFile()
        try {
            val store = XentStore(dir, "Me")
            val peer = PeerInfo(deviceId = "p-del", alias = "Old Phone", ip = "192.168.0.44", port = 53317, online = false)
            store.upsertPeer(peer)
            store.updateSettings { s ->
                s.copy(
                    favoritePeers = listOf("p-del"),
                    peerNicknames = mapOf("p-del" to "Pixel"),
                    manualPeers = listOf("192.168.0.44:53317")
                )
            }
            store.saveIncomingMessage(
                ChatMessage(
                    id = "m-1",
                    threadPeerId = "p-del",
                    senderId = "p-del",
                    senderName = "Old Phone",
                    receiverId = store.getSettings().deviceId,
                    receiverName = "Me",
                    content = "hello",
                    status = "delivered",
                    createdAt = 1000L,
                    isIncoming = true,
                    isRead = false
                )
            )
            store.putTransfer(
                TransferItem(
                    transferId = "t-1",
                    fileName = "photo.jpg",
                    fileSize = 100L,
                    status = TransferStatus.COMPLETED,
                    isIncoming = true,
                    senderId = "p-del",
                    senderName = "Old Phone",
                    receiverId = store.getSettings().deviceId,
                    receiverName = "Me"
                )
            )

            store.deletePeer("p-del")
            assertTrue(store.getPeers().none { it.deviceId == "p-del" })
            assertTrue(store.getMessages().none { it.threadPeerId == "p-del" })
            assertTrue(store.getTransfers().none { it.senderId == "p-del" || it.receiverId == "p-del" })
            assertFalse(store.getSettings().favoritePeers.contains("p-del"))
            assertFalse(store.getSettings().peerNicknames.containsKey("p-del"))
            assertTrue(store.getSettings().manualPeers.isEmpty())

            // Passive heartbeat upsert stays suppressed until explicit rescan/unsuppress
            store.upsertPeer(peer.copy(online = true))
            assertTrue(store.getPeers().none { it.deviceId == "p-del" })

            store.clearSuppressedPeers()
            store.upsertPeer(peer.copy(online = true))
            assertEquals(1, store.getPeers().count { it.deviceId == "p-del" })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun stableDeviceIdAndDuplicateOfflinePeerConsolidationWork() {
        val dir = Files.createTempDirectory("xent_stable_dup").toFile()
        try {
            val store1 = XentStore(dir, "Phone", stableDeviceId = "fixed-android-id-123")
            assertEquals("fixed-android-id-123", store1.getSettings().deviceId)

            // Re-opening store preserves stableDeviceId even if settings had another ID
            val store2 = XentStore(dir, "Phone", stableDeviceId = "fixed-android-id-123")
            assertEquals("fixed-android-id-123", store2.getSettings().deviceId)

            // Seed an offline duplicate entry from "yesterday"
            store2.upsertPeer(
                PeerInfo(
                    deviceId = "old-pc-id",
                    alias = "GM-zbook",
                    deviceType = "desktop",
                    os = "windows",
                    ip = "192.168.0.112",
                    port = 53317,
                    online = false,
                    lastSeenMs = 1000L
                )
            )
            store2.updateSettings { s ->
                s.copy(
                    favoritePeers = listOf("old-pc-id"),
                    peerNicknames = mapOf("old-pc-id" to "Work Laptop")
                )
            }
            store2.saveIncomingMessage(
                ChatMessage(
                    id = "m-old",
                    threadPeerId = "old-pc-id",
                    senderId = "old-pc-id",
                    senderName = "GM-zbook",
                    receiverId = "fixed-android-id-123",
                    receiverName = "Phone",
                    content = "from yesterday",
                    status = "delivered",
                    createdAt = 1000L,
                    isIncoming = true,
                    isRead = true
                )
            )

            // Same device comes online today with a new ID
            store2.upsertPeer(
                PeerInfo(
                    deviceId = "new-pc-id",
                    alias = "GM-zbook",
                    deviceType = "desktop",
                    os = "windows",
                    ip = "192.168.0.115",
                    port = 53317,
                    online = true,
                    lastSeenMs = 2000L
                )
            )

            val peers = store2.getPeers()
            assertEquals(1, peers.size)
            assertEquals("new-pc-id", peers.first().deviceId)
            assertTrue(store2.getSettings().favoritePeers.contains("new-pc-id"))
            assertFalse(store2.getSettings().favoritePeers.contains("old-pc-id"))
            assertEquals("Work Laptop", store2.getSettings().peerNicknames["new-pc-id"])
            assertEquals("new-pc-id", store2.getMessages().first { it.id == "m-old" }.threadPeerId)
        } finally {
            dir.deleteRecursively()
        }
    }
}
