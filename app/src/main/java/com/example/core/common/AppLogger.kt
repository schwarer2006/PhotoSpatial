package com.example.core.common

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel {
    DEBUG, INFO, WARN, ERROR
}

data class LogEntry(
    val timestampMillis: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

/**
 * Local-only ring-buffer logger. Never transmits logs over any network.
 */
object AppLogger {
    private const val MAX_ENTRIES = 250
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun i(tag: String, message: String) = record(LogLevel.INFO, tag, message)
    fun d(tag: String, message: String) = record(LogLevel.DEBUG, tag, message)
    fun w(tag: String, message: String) = record(LogLevel.WARN, tag, message)
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val full = if (throwable != null) "$message (${throwable.javaClass.simpleName}: ${throwable.message})" else message
        record(LogLevel.ERROR, tag, full)
    }

    private fun record(level: LogLevel, tag: String, message: String) {
        runCatching {
            when (level) {
                LogLevel.DEBUG -> Log.d(tag, message)
                LogLevel.INFO -> Log.i(tag, message)
                LogLevel.WARN -> Log.w(tag, message)
                LogLevel.ERROR -> Log.e(tag, message)
            }
        }
        val entry = LogEntry(System.currentTimeMillis(), level, tag, message)
        _entries.update { current ->
            (current + entry).takeLast(MAX_ENTRIES)
        }
    }

    fun formatTimestamp(millis: Long): String {
        val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return fmt.format(Date(millis))
    }
}
