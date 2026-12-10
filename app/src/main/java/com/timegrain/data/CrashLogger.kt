package com.timegrain.data

import android.content.Context
import android.os.Build
import com.timegrain.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 崩溃收集：把堆栈写到本地文件，用户手动复制给开发者。
 * 不上传，不发网络请求。
 */
object CrashLogger {
    private const val DIR = "crashes"

    fun install(context: Context) {
        val app = context.applicationContext
        val default = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { save(app, thread, e) }
            default?.uncaughtException(thread, e)
        }
    }

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    private fun save(context: Context, thread: Thread, e: Throwable) {
        val sw = StringWriter()
        e.printStackTrace(PrintWriter(sw))
        val text = buildString {
            appendLine("时间: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
            appendLine("版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("系统: Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("线程: ${thread.name}")
            appendLine()
            appendLine(sw.toString())
        }
        val file = File(dir(context), "crash_${System.currentTimeMillis()}.txt")
        runCatching { file.writeText(text) }
        // 只留最近 10 条
        list(context).drop(10).forEach { runCatching { it.delete() } }
    }

    fun list(context: Context): List<File> {
        val files = dir(context).listFiles() ?: return emptyList()
        return files.filter { it.isFile }.sortedByDescending { it.name }
    }

    fun count(context: Context): Int = list(context).size

    fun readAll(context: Context): String {
        val files = list(context)
        if (files.isEmpty()) return ""
        return files.joinToString("\n\n──────────\n\n") { f ->
            runCatching { f.readText() }.getOrDefault("")
        }
    }

    fun clear(context: Context) {
        list(context).forEach { runCatching { it.delete() } }
    }
}
