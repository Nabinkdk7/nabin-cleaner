package com.nabincleaner.app.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Reads files from folders the user explicitly grants via the Storage Access Framework.
 * This is the privacy-friendly way to access public folders on Android 11+.
 */
class SafFileRepository(private val context: Context) {

    suspend fun listFiles(
        treeUris: List<Uri>,
        minBytes: Long,
        onProgress: (String) -> Unit = {}
    ): List<SafFile> = withContext(Dispatchers.IO) {
        val out = mutableListOf<SafFile>()
        treeUris.forEachIndexed { index, uri ->
            coroutineContext.ensureActive()
            onProgress("Reading granted folder ${index + 1}/${treeUris.size}…")
            val root = DocumentFile.fromTreeUri(context, uri) ?: return@forEachIndexed
            walk(root, 0, 10) { file ->
                val size = file.length()
                if (size >= minBytes) {
                    out += SafFile(
                        uri = file.uri,
                        displayName = file.name ?: file.uri.lastPathSegment ?: "File",
                        sizeBytes = size,
                        rootLabel = root.name ?: "Granted folder"
                    )
                }
            }
        }
        out.distinctBy { it.uri.toString() }.sortedByDescending { it.sizeBytes }.take(300)
    }

    suspend fun findDuplicates(
        treeUris: List<Uri>,
        onProgress: (String) -> Unit = {}
    ): List<SafDuplicateGroup> = withContext(Dispatchers.IO) {
        val candidates = mutableListOf<SafFile>()
        treeUris.forEach { uri ->
            val root = DocumentFile.fromTreeUri(context, uri) ?: return@forEach
            walk(root, 0, 9) { file ->
                val size = file.length()
                if (size >= 64 * 1024) {
                    candidates += SafFile(
                        uri = file.uri,
                        displayName = file.name ?: file.uri.lastPathSegment ?: "File",
                        sizeBytes = size,
                        rootLabel = root.name ?: "Granted folder"
                    )
                }
            }
        }
        val bySize = candidates.groupBy { it.sizeBytes }.filter { it.value.size > 1 && it.key > 0 }
        val groups = mutableListOf<SafDuplicateGroup>()
        for ((size, files) in bySize) {
            coroutineContext.ensureActive()
            val byHash = mutableMapOf<String, MutableList<SafFile>>()
            files.forEach { f ->
                val hash = hashFull(f.uri) ?: return@forEach
                byHash.getOrPut(hash) { mutableListOf() }.add(f)
            }
            byHash.forEach { (hash, dupes) ->
                if (dupes.size > 1) groups += SafDuplicateGroup(hash, size, dupes.sortedBy { it.uri.toString() })
            }
        }
        onProgress("")
        groups.sortedByDescending { it.reclaimableBytes }.take(100)
    }

    suspend fun delete(uris: List<Uri>): Pair<Int, Long> = withContext(Dispatchers.IO) {
        var count = 0
        var freed = 0L
        uris.forEach { uri ->
            coroutineContext.ensureActive()
            val doc = DocumentFile.fromSingleUri(context, uri)
            val size = doc?.length() ?: 0L
            if (doc?.delete() == true) {
                count++
                freed += size
            }
        }
        count to freed
    }

    private fun hashFull(uri: Uri): String? = runCatching {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                md.update(buffer, 0, read)
            }
        } ?: return null
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun walk(
        dir: DocumentFile,
        depth: Int,
        maxDepth: Int,
        onFile: (DocumentFile) -> Unit
    ) {
        if (depth >= maxDepth || !dir.isDirectory) return
        dir.listFiles().forEach { child ->
            if (child.isDirectory) walk(child, depth + 1, maxDepth, onFile)
            else if (child.isFile && child.canRead()) onFile(child)
        }
    }
}

data class SafFile(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val rootLabel: String
)

data class SafDuplicateGroup(
    val hash: String,
    val sizeBytes: Long,
    val files: List<SafFile>
) {
    val reclaimableBytes: Long get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
}
