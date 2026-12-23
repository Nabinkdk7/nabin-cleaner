package com.nabincleaner.app.util

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import java.io.File
import java.security.MessageDigest

object FormatUtils {
    fun bytes(context: Context, value: Long): String =
        Formatter.formatFileSize(context, value.coerceAtLeast(0L))

    fun bytesShort(value: Long): String {
        val v = value.coerceAtLeast(0L).toDouble()
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var size = v
        var i = 0
        while (size >= 1024 && i < units.lastIndex) {
            size /= 1024
            i++
        }
        return if (i == 0) "${size.toInt()} ${units[i]}" else String.format("%.1f %s", size, units[i])
    }

    fun percent(used: Long, total: Long): Int {
        if (total <= 0) return 0
        return ((used.toDouble() / total.toDouble()) * 100).toInt().coerceIn(0, 100)
    }
}

data class StorageInfo(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long
) {
    val usedPercent: Int get() = FormatUtils.percent(usedBytes, totalBytes)
}

object StorageUtils {
    fun internalStorage(): StorageInfo {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.blockSizeLong * stat.blockCountLong
        val free = stat.blockSizeLong * stat.availableBlocksLong
        return StorageInfo(totalBytes = total, usedBytes = total - free, freeBytes = free)
    }

    fun readablePath(file: File): String = try {
        file.canonicalPath
    } catch (_: Exception) {
        file.absolutePath
    }

    fun isProbablyTemp(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith(".tmp") || n.endsWith(".temp") || n.endsWith(".log")
                || n.endsWith(".bak") || n.endsWith(".old") || n.startsWith("~")
                || n.endsWith(".chk") || n.endsWith(".ds_store")
    }

    fun isThumbnailLike(file: File): Boolean {
        val p = file.absolutePath.lowercase()
        return p.contains(".thumbnails") || p.contains("/thumbnails/") || p.contains("thumbcache")
    }

    fun sha256Full(file: File): String? {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    md.update(buffer, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    fun sha256Prefix(file: File, limitBytes: Long = 256 * 1024): String? {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var remaining = limitBytes
                while (remaining > 0) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = input.read(buffer, 0, toRead)
                    if (read <= 0) break
                    md.update(buffer, 0, read)
                    remaining -= read
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}

fun File.safeListFiles(): List<File> = try {
    this.listFiles()?.toList().orEmpty()
} catch (_: Exception) {
    emptyList()
}

fun File.sizeSafe(): Long = try {
    if (this.isFile) this.length() else 0L
} catch (_: Exception) {
    0L
}
