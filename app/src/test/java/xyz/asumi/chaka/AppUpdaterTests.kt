package xyz.asumi.chaka

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.asumi.chaka.core.AppUpdaterCore
import xyz.asumi.chaka.protocol.ProtocolV1
import xyz.asumi.chaka.protocol.UpdateInfo
import java.io.File
import java.security.MessageDigest

class AppUpdaterTests {
    @Test
    fun apkUrlAndSha256Validation() {
        assertTrue(AppUpdaterCore.isValidApkUrl("https://releases.example.invalid/Chaka-0.1.0-android-arm64.apk"))
        assertFalse(AppUpdaterCore.isValidApkUrl("http://releases.example.invalid/Chaka-0.1.0-android-arm64.apk"))
        assertFalse(AppUpdaterCore.isValidApkUrl("https://releases.example.invalid/Chaka-0.1.0.zip"))

        val validHash = "a".repeat(64)
        assertTrue(AppUpdaterCore.isValidSha256Hex(validHash))
        assertFalse(AppUpdaterCore.isValidSha256Hex("a".repeat(63)))
        assertFalse(AppUpdaterCore.isValidSha256Hex("z".repeat(64)))

        val infoWithHash = UpdateInfo(
            status = ProtocolV1.UPDATE_AVAILABLE,
            downloadUrl = "https://releases.example.invalid/app.apk",
            sha256 = validHash,
        )
        val infoWithoutHash = infoWithHash.copy(sha256 = null)
        assertTrue(AppUpdaterCore.canAutoStage(infoWithHash))
        assertFalse(AppUpdaterCore.canAutoStage(infoWithoutHash))
        assertTrue(AppUpdaterCore.canInteractiveInstall(infoWithoutHash))
    }

    @Test
    fun abiPlatformTokenAndLocalChecksumVerification() {
        assertEquals("android-arm64", AppUpdaterCore.platformTokenForAbis(listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals("android-amd64", AppUpdaterCore.platformTokenForAbis(listOf("x86_64")))
        assertEquals("android-universal", AppUpdaterCore.platformTokenForAbis(emptyList()))

        val tmp = File.createTempFile("chaka-apk-test", ".apk")
        try {
            val payload = "chaka-android-test-apk".toByteArray()
            tmp.writeBytes(payload)
            val expected = MessageDigest.getInstance("SHA-256")
                .digest(payload)
                .joinToString("") { "%02x".format(it) }

            assertEquals(expected, AppUpdaterCore.verifyLocalApk(tmp, expected, requireSha256 = true))

            var mismatchCaught = false
            try {
                AppUpdaterCore.verifyLocalApk(tmp, "0".repeat(64), requireSha256 = true)
            } catch (_: IllegalStateException) {
                mismatchCaught = true
            }
            assertTrue(mismatchCaught)
        } finally {
            tmp.delete()
        }
    }
}
