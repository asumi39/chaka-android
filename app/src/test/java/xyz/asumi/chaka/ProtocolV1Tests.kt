package xyz.asumi.chaka

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.asumi.chaka.core.ClientLogBuffer
import xyz.asumi.chaka.protocol.AnnouncementInfo
import xyz.asumi.chaka.protocol.ByteFormat
import xyz.asumi.chaka.protocol.LogsResult
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.protocol.Quota
import xyz.asumi.chaka.protocol.StateSnapshot
import xyz.asumi.chaka.protocol.UpdateInfo
import java.time.Instant

class ProtocolV1Tests {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun snapshotDecodesFullWirePayloadAndIgnoresUnknownFields() {
        val raw = """
            {
              "connected": true,
              "trayState": "proxy_tailnet",
              "mode": "rule",
              "tunnelMode": "tun",
              "selectedNode": "🇯🇵DR-Hysteria2",
              "account": {
                "bound": true,
                "code": "alice",
                "baseUrl": "https://portal.example.invalid/sub/abc",
                "updateIntervalSecs": 3600,
                "quota": {
                  "uploadBytes": 512,
                  "downloadBytes": 512,
                  "totalBytes": 4096
                },
                "dailyTraffic": [
                  {"day": "2026-12-28", "uploadBytes": 100, "downloadBytes": 200}
                ]
              },
              "groups": [
                {
                  "id": "jp_direct",
                  "label": "Japan",
                  "nodes": [
                    {
                      "name": "🇯🇵DR-Hysteria2",
                      "title": "JP Hysteria2",
                      "region": "jp",
                      "tier": "direct",
                      "encrypted": true,
                      "delayMs": 140
                    }
                  ]
                }
              ],
              "tailnets": [
                {"id": "tn-1", "name": "Personal", "active": true, "ips": ["100.64.0.10"], "status": "running"}
              ],
              "activeTailnetId": "tn-1",
              "futureField": "ignored"
            }
        """.trimIndent()

        val snap = json.decodeFromString<StateSnapshot>(raw)
        assertTrue(snap.connected)
        assertEquals(ProtocolV1.TRAY_PROXY_TAILNET, snap.trayState)
        assertEquals("portal.example.invalid", snap.account.serviceHost)
        assertEquals(1024L, snap.account.quota.usedBytes)
        assertEquals(25, (snap.account.quota.fraction * 100).toInt())
        assertEquals("100.64.0.10", snap.activeTailnet?.ips?.first())
        assertNotNull(snap.selectedNodeItem)
        assertEquals("JP", snap.selectedNodeItem?.countryCode)
        assertTrue(snap.selectedNodeItem?.isEncrypted == true)

        val differentTime = snap.copy(updatedAtUnix = 9999L)
        assertTrue(snap.isSemanticallyEqual(differentTime))
        assertFalse(snap.isSemanticallyEqual(snap.copy(connected = false)))
    }

    @Test
    fun announcementValidatesHttpsAndExpiry() {
        val now = Instant.parse("2026-12-28T12:00:00Z")
        val valid = AnnouncementInfo(id = "a1", url = "https://notice.example.invalid/msg", expiresAt = "2026-12-28")
        assertNotNull(valid.validUrl)
        assertFalse(valid.isExpired(now))

        val expired = AnnouncementInfo(id = "a2", url = "https://notice.example.invalid/msg", expiresAt = "2026-12-27")
        assertTrue(expired.isExpired(now))

        val insecure = AnnouncementInfo(id = "a3", url = "http://notice.example.invalid/msg")
        assertNull(insecure.validUrl)
    }

    @Test
    fun byteFormatAndUpdateLabels() {
        assertEquals("0 B", ByteFormat.human(0))
        assertEquals("1.0 KB", ByteFormat.human(1024))
        assertEquals("1.5 MB", ByteFormat.human((1.5 * 1024 * 1024).toLong()))

        val q = Quota(uploadBytes = 100, downloadBytes = 200, totalBytes = 0)
        assertTrue(q.isUnlimited)
        assertFalse(q.isOverQuota)

        val u = UpdateInfo(
            status = ProtocolV1.UPDATE_AVAILABLE,
            currentVersion = "0.1.0",
            latestVersion = "0.2.0",
            downloadUrl = "https://updates.example.invalid/app.apk",
        )
        assertEquals("v0.2.0", u.displayLatestVersion)
        assertEquals("https://updates.example.invalid/app.apk", u.actionUrl)
    }

    @Test
    fun logsResultDecodesRuntimeStatsAndEntries() {
        val raw = """
            {
              "entries": [
                {"seq": 1, "time": "2027-01-02T01:02:03.456Z", "level": "info", "source": "core", "message": "started"},
                {"seq": 2, "time": "2027-01-02T01:02:04.000Z", "level": "warn", "source": "mihomo", "message": "retry"}
              ],
              "nextSeq": 2,
              "dropped": 0,
              "logLevel": "warn",
              "stats": {
                "coreVersion": "0.2.0",
                "goos": "android",
                "goarch": "arm64",
                "pid": 100,
                "uptimeSeconds": 90,
                "heapAllocBytes": 1048576,
                "heapSysBytes": 2097152,
                "numGC": 4,
                "goroutines": 18,
                "gomaxprocs": 2,
                "uploadBytes": 2048,
                "downloadBytes": 4096,
                "connections": 2,
                "mobileMode": true
              }
            }
        """.trimIndent()

        val res = json.decodeFromString<LogsResult>(raw)
        assertEquals(2L, res.nextSeq)
        assertEquals("warn", res.logLevel)
        assertEquals(2, res.entries.size)
        assertEquals("mihomo", res.entries[1].source)
        assertNotNull(res.stats)
        assertEquals("0.2.0", res.stats?.coreVersion)
        assertTrue(res.stats?.mobileMode == true)
    }

    @Test
    fun clientLogBufferWrapsAndClears() {
        val buf = ClientLogBuffer(capacity = 3)
        buf.append("info", "one")
        buf.append("warning", "two")
        buf.append("err", "three")
        buf.append("debug", "four")
        buf.append("info", "   ")

        val snap = buf.snapshot()
        assertEquals(3, snap.size)
        assertEquals(listOf("two", "three", "four"), snap.map { it.message })
        assertEquals(listOf("warn", "error", "debug"), snap.map { it.level })
        assertTrue(snap.all { it.source == "client" })

        buf.clear()
        assertTrue(buf.snapshot().isEmpty())
    }
}
