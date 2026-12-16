package com.krishna.ksflix.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.krishna.ksflix.BuildConfig
import com.krishna.ksflix.data.config.ApiConfigManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class NoticeInfo(
    val id: String,
    val title: String,
    val message: String,
    val buttonText: String,
    val url: String
)

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String,
    val isUpdateAvailable: Boolean,
    val notice: NoticeInfo? = null
)

class AppUpdater(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val config: ApiConfigManager
) {
    suspend fun checkForUpdate(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = config.updateManifestUrl.trim()
            if (baseUrl.isBlank() || (!baseUrl.startsWith("http://", true) && !baseUrl.startsWith("https://", true))) {
                error("Update manifest URL is not configured")
            }
            val sep = if (baseUrl.contains("?")) "&" else "?"
            val url = "${baseUrl}${sep}t=${System.currentTimeMillis()}"
            val req = Request.Builder().url(url).header("Cache-Control", "no-cache").get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Update server returned HTTP ${resp.code}")
                val json = JSONObject(resp.body?.string().orEmpty())
                val remoteCode = json.optInt("versionCode", BuildConfig.VERSION_CODE)
                val remoteName = json.optString("versionName", BuildConfig.VERSION_NAME)
                val apkUrl = json.optString("apkUrl", "")
                val changelog = json.optString("changelog", "Bug fixes and performance improvements.")

                val nObj = json.optJSONObject("notice")
                val notice = if (nObj != null && nObj.optString("message").isNotBlank()) {
                    NoticeInfo(
                        id = nObj.optString("id", "notice_default"),
                        title = nObj.optString("title", "Announcement"),
                        message = nObj.optString("message", ""),
                        buttonText = nObj.optString("buttonText", "Open"),
                        url = nObj.optString("url", "")
                    )
                } else null

                UpdateInfo(
                    versionCode = remoteCode,
                    versionName = remoteName,
                    apkUrl = apkUrl,
                    changelog = changelog,
                    isUpdateAvailable = remoteCode > BuildConfig.VERSION_CODE && apkUrl.startsWith("http"),
                    notice = notice
                )
            }
        }
    }

    suspend fun downloadUpdateApk(
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "ksflix-update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder().url(apkUrl).get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("APK download HTTP ${resp.code}")
                val total = resp.body?.contentLength() ?: -1L
                val stream = resp.body?.byteStream() ?: error("Empty APK response")
                var downloaded = 0L

                FileOutputStream(outFile).use { fos ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        fos.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            onProgress(((downloaded * 100L) / total).toInt().coerceIn(0, 100))
                        }
                    }
                    fos.flush()
                }
            }
            onProgress(100)
            outFile
        }
    }

    fun installApk(apkFile: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
