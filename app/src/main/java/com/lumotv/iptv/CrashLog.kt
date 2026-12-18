package com.lumotv.iptv

import android.app.Application
import android.content.Context
import android.os.Process
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Registra el último cierre inesperado en filesDir/last_crash.txt para poder diagnosticarlo
 * desde el propio televisor (Ajustes) sin ADB.
 */
object CrashLog {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_READ_CHARS = 4000
    private const val MAX_UI_CHARS = 500

    @Volatile
    private var installed = false

    fun install(app: Application) {
        if (installed) return
        installed = true
        val appContext = app.applicationContext ?: app
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeCrash(appContext, thread, throwable) }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                runCatching { Process.killProcess(Process.myPid()) }
                exitProcess(10)
            }
        }
    }

    private fun writeCrash(appContext: Context, thread: Thread, throwable: Throwable) {
        val file = File(appContext.filesDir, FILE_NAME)
        val stamp = runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).format(Date())
        }.getOrDefault("?")
        val runtime = Runtime.getRuntime()
        val mb = 1024L * 1024L
        val maxMb = runtime.maxMemory() / mb
        val totalMb = runtime.totalMemory() / mb
        val freeMb = runtime.freeMemory() / mb
        val stack = runCatching { throwable.stackTraceToString() }.getOrElse { throwable.toString() }
        val text = buildString {
            append("Fecha: ").append(stamp).append('\n')
            append("Hilo: ").append(thread.name).append('\n')
            append("Memoria: max=").append(maxMb).append(" MB, total=").append(totalMb)
                .append(" MB, libre=").append(freeMb).append(" MB\n")
            append(stack)
            if (!stack.endsWith("\n")) append('\n')
        }
        runCatching { file.writeText(text) }
    }

    fun readLast(appContext: Context): String? {
        val text = runCatching {
            val file = File(appContext.filesDir, FILE_NAME)
            if (file.isFile) file.readText().take(MAX_READ_CHARS) else null
        }.getOrNull()
        return text?.takeIf { it.isNotBlank() }
    }

    fun formatForUi(appContext: Context): String? {
        val raw = readLast(appContext) ?: return null
        val preview = raw.lineSequence().take(8).joinToString("\n").take(MAX_UI_CHARS)
        return preview.takeIf { it.isNotBlank() }
    }

    fun clear(appContext: Context) {
        runCatching { File(appContext.filesDir, FILE_NAME).delete() }
    }
}
