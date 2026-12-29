package xyz.asumi.chaka.updater

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.asumi.chaka.core.AppUpdaterCore
import xyz.asumi.chaka.platform.AndroidPlatform
import xyz.asumi.chaka.protocol.UpdateInfo
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

class InstallPermissionRequiredException : IllegalStateException("Install unknown apps permission required")

class AndroidAppUpdater(private val context: Context) {
    private val updatesDir: File
        get() = File(context.cacheDir, "updates").apply { mkdirs() }

    suspend fun downloadAndVerify(
        info: UpdateInfo,
        useLocalProxy: Boolean,
        requireSha256: Boolean,
        onProgress: (Double) -> Unit,
        onVerifying: () -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val urlStr = info.downloadUrl?.trim().orEmpty()
        if (!AppUpdaterCore.isValidApkUrl(urlStr)) {
            throw IllegalArgumentException("Update download URL must be a valid HTTPS .apk link.")
        }
        val verToken = AppUpdaterCore.sanitizeVersionToken(info.latestVersion)
        val tmpFile = File(updatesDir, "Chaka-$verToken.apk.part")
        val finalFile = File(updatesDir, "Chaka-$verToken.apk")
        tmpFile.delete()

        val downloaded = runCatching {
            streamDownload(urlStr, tmpFile, useLocalProxy, onProgress)
        }.recoverCatching { err ->
            if (!useLocalProxy) throw err
            tmpFile.delete()
            streamDownload(urlStr, tmpFile, useLocalProxy = false, onProgress = onProgress)
        }.getOrThrow()

        if (!downloaded) {
            throw IllegalStateException("Download did not complete.")
        }

        onVerifying()
        AppUpdaterCore.verifyLocalApk(tmpFile, info.sha256, requireSha256 = requireSha256)

        if (finalFile.exists()) finalFile.delete()
        if (!tmpFile.renameTo(finalFile)) {
            tmpFile.copyTo(finalFile, overwrite = true)
            tmpFile.delete()
        }
        // Remove older cached APK files to keep storage clean.
        updatesDir.listFiles()?.forEach { f ->
            if (f.name != finalFile.name && f.name.endsWith(".apk")) f.delete()
        }
        finalFile
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun installApk(apkFile: File) {
        if (!apkFile.isFile) {
            throw IllegalStateException("Update APK file no longer exists.")
        }
        if (!canRequestPackageInstalls()) {
            AndroidPlatform.openUnknownSourcesSettings(context)
            throw InstallPermissionRequiredException()
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun streamDownload(
        urlStr: String,
        target: File,
        useLocalProxy: Boolean,
        onProgress: (Double) -> Unit,
    ): Boolean {
        val url = URL(urlStr)
        val proxy = if (useLocalProxy) {
            Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 7893))
        } else {
            Proxy.NO_PROXY
        }
        val conn = (url.openConnection(proxy) as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.android.package-archive,*/*")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Update server returned HTTP $code.")
            }
            val total = conn.contentLengthLong
            var readTotal = 0L
            var lastReported = -1.0
            conn.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        readTotal += n
                        if (total > 0L) {
                            val frac = (readTotal.toDouble() / total.toDouble()).coerceIn(0.0, 1.0)
                            if (frac - lastReported >= 0.01 || frac >= 1.0) {
                                lastReported = frac
                                onProgress(frac)
                            }
                        }
                    }
                }
            }
            return readTotal > 0L
        } finally {
            conn.disconnect()
        }
    }
}
