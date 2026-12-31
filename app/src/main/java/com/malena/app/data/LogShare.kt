package com.malena.app.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import androidx.core.content.FileProvider
import com.malena.app.BuildConfig
import com.malena.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 分享日志（对齐 Flutter 设置页「分享日志」）：收集本进程 logcat + 设备/版本信息，
 * 写到 cacheDir/logs/ 后经 FileProvider 用系统分享面板发出。
 * 注意：stream 地址里的鉴权参数也可能进日志，分享前由用户自行确认接收方。
 */
suspend fun shareLogs(context: Context) {
    val file = withContext(Dispatchers.IO) { collectLogs(context) }
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_SUBJECT,
            context.getString(R.string.share_logs_subject, BuildConfig.VERSION_NAME),
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.settings_share_logs)),
    )
}

private fun collectLogs(context: Context): File {
    val dir = File(context.cacheDir, "logs").apply { mkdirs() }
    // 只保留最新一份，避免缓存堆积
    dir.listFiles()?.forEach { it.delete() }
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val file = File(dir, "malena-log-$stamp.txt")

    val header = buildString {
        appendLine("Malena ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
        appendLine("---- logcat (pid ${Process.myPid()}) ----")
    }

    val logcat = try {
        val proc = Runtime.getRuntime().exec(
            arrayOf("logcat", "-d", "-v", "threadtime", "--pid=${Process.myPid()}"),
        )
        val text = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        // 只留最近 3000 行，文件不至于过大
        text.lineSequence().toList().takeLast(3000).joinToString("\n")
    } catch (e: Exception) {
        "logcat failed: ${e.message}"
    }

    file.writeText(header + logcat + "\n")
    return file
}
