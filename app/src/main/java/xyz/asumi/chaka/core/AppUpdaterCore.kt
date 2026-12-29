package xyz.asumi.chaka.core

import xyz.asumi.chaka.protocol.UpdateInfo
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

enum class AppUpdateStage {
    Idle,
    Downloading,
    Verifying,
    ReadyToInstall,
    Failed,
}

data class AppUpdatePhase(
    val stage: AppUpdateStage = AppUpdateStage.Idle,
    val progress: Double = 0.0,
    val version: String? = null,
    val apkPath: String? = null,
    val error: String? = null,
) {
    val isTransferring: Boolean
        get() = stage == AppUpdateStage.Downloading || stage == AppUpdateStage.Verifying

    companion object {
        val Idle = AppUpdatePhase()
    }
}

/**
 * Pure JVM-testable APK update validation and SHA-256 verification helpers.
 */
object AppUpdaterCore {
    fun isValidApkUrl(raw: String?): Boolean {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return false
        return runCatching {
            val uri = URI(s)
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.path.lowercase(Locale.ROOT).endsWith(".apk")
        }.getOrDefault(false)
    }

    fun isValidSha256Hex(raw: String?): Boolean {
        val s = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (s.length != 64) return false
        return s.all { it in '0'..'9' || it in 'a'..'f' }
    }

    fun computeFileSha256(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    fun canAutoStage(info: UpdateInfo): Boolean =
        isValidApkUrl(info.downloadUrl) && isValidSha256Hex(info.sha256)

    fun canInteractiveInstall(info: UpdateInfo): Boolean =
        isValidApkUrl(info.downloadUrl)

    fun sanitizeVersionToken(raw: String?): String {
        val clean = (raw ?: "latest")
            .map { if (it.isLetterOrDigit() || it == '.' || it == '_' || it == '-') it else '-' }
            .joinToString("")
            .trim('-', '.')
        return clean.ifEmpty { "latest" }
    }

    fun platformTokenForAbis(supportedAbis: List<String>): String {
        val normalized = supportedAbis.map { it.lowercase(Locale.ROOT) }
        return when {
            normalized.any { it == "arm64-v8a" || it == "arm64" } -> "android-arm64"
            normalized.any { it == "x86_64" || it == "amd64" } -> "android-amd64"
            normalized.isNotEmpty() -> "android-${normalized.first()}"
            else -> "android-universal"
        }
    }

    fun verifyLocalApk(apkFile: File, expectedSha256: String?, requireSha256: Boolean = true): String {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            throw IllegalStateException("Downloaded APK file is missing or empty.")
        }
        val actual = computeFileSha256(apkFile)
            ?: throw IllegalStateException("Unable to read downloaded APK.")
        val expected = expectedSha256?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (requireSha256 && !isValidSha256Hex(expected)) {
            throw IllegalStateException("Automatic download requires a valid SHA-256 checksum.")
        }
        if (expected.isNotEmpty() && actual != expected) {
            throw IllegalStateException(
                "APK checksum mismatch (expected ${expected.take(12)}, got ${actual.take(12)}).",
            )
        }
        return actual
    }
}
