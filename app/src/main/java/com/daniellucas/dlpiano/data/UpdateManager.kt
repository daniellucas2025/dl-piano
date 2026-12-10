package com.daniellucas.dlpiano.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.daniellucas.dlpiano.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String
)

object UpdateManager {
    private const val VERSION_URL = "https://daniellucas2025.github.io/dlpiano-version.json"

    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(VERSION_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) return@withContext null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            val remoteCode = json.optInt("versionCode", 0)
            if (remoteCode > BuildConfig.VERSION_CODE) {
                AppUpdateInfo(
                    versionCode = remoteCode,
                    versionName = json.optString("versionName", "Nova versão"),
                    apkUrl = json.optString("apkUrl", ""),
                    notes = json.optString("notes", "Melhorias e correções.")
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        if (apkUrl.isBlank()) return@withContext false
        try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "dlpiano-update.apk")
            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10000
                readTimeout = 20000
                instanceFollowRedirects = true
            }
            if (conn.responseCode != 200) return@withContext false
            val total = conn.contentLength.toFloat().coerceAtLeast(1f)
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16384)
                    var readSum = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        readSum += n
                        onProgress((readSum / total).coerceIn(0f, 1f))
                    }
                }
            }

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(intent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
