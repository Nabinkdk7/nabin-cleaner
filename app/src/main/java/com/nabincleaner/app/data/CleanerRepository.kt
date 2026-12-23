package com.nabincleaner.app.data

import android.content.Context
import android.os.SystemClock
import com.nabincleaner.app.util.StorageUtils
import com.nabincleaner.app.util.safeListFiles
import com.nabincleaner.app.util.sizeSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

class CleanerRepository(private val context: Context) {

    suspend fun scanJunk(
        onProgress: (String) -> Unit = {}
    ): JunkScanResult = withContext(Dispatchers.IO) {
        val start = SystemClock.elapsedRealtime()
        val items = mutableListOf<JunkItem>()
        val seen = HashSet<String>()
        val roots = scanRoots()

        fun addItem(file: File, category: CleanCategory, isDir: Boolean = false) {
            val path = try { file.canonicalPath } catch (_: Exception) { file.absolutePath }
            if (!seen.add(path)) return
            val size = if (isDir) dirSize(file) else file.sizeSafe()
            if (size <= 0L && !isDir) return
            items += JunkItem(
                id = "$category|$path",
                path = path,
                name = file.name.ifBlank { path.substringAfterLast('/') },
                sizeBytes = size,
                category = category,
                isDirectory = isDir,
                selectable = true,
                selected = true
            )
        }

        // 1) Own app caches (always safe & accessible)
        onProgress("Scanning app cache…")
        listOfNotNull(context.cacheDir, context.externalCacheDir, context.codeCacheDir).forEach { dir ->
            walkFiles(dir, maxDepth = 8) { f ->
                coroutineContext.ensureActive()
                if (f.isFile) addItem(f, CleanCategory.APP_CACHE)
            }
        }

        // 2) Temp/log/thumbnail files in accessible storage roots
        onProgress("Scanning temporary & log files…")
        roots.forEach { root ->
            coroutineContext.ensureActive()
            walkFiles(root, maxDepth = 6) { f ->
                coroutineContext.ensureActive()
                if (!f.isFile) return@walkFiles
                val name = f.name
                when {
                    StorageUtils.isThumbnailLike(f) -> addItem(f, CleanCategory.THUMBNAILS)
                    name.lowercase().endsWith(".log") -> addItem(f, CleanCategory.LOG_FILES)
                    StorageUtils.isProbablyTemp(name) -> addItem(f, CleanCategory.TEMP_FILES)
                }
            }
        }

        // 3) Empty folders (only inside app-specific external dirs to be safe)
        onProgress("Looking for empty folders…")
        context.getExternalFilesDirs(null).filterNotNull().forEach { ext ->
            val root = ext.parentFile ?: ext
            walkDirsBottomUp(root, maxDepth = 5) { d ->
                val children = d.safeListFiles()
                if (children.isEmpty() && d != root) addItem(d, CleanCategory.EMPTY_FOLDERS, isDir = true)
            }
        }

        val total = items.sumOf { it.sizeBytes }
        JunkScanResult(
            items = items.sortedWith(compareByDescending<JunkItem> { it.sizeBytes }.thenBy { it.name }),
            totalBytes = total,
            scannedLocations = roots.size,
            scanDurationMs = SystemClock.elapsedRealtime() - start
        )
    }

    suspend fun findLargeFiles(
        minBytes: Long = 25L * 1024L * 1024L,
        onProgress: (String) -> Unit = {}
    ): List<LargeFileItem> = withContext(Dispatchers.IO) {
        val roots = userVisibleRoots()
        val out = mutableListOf<LargeFileItem>()
        val seen = HashSet<String>()
        onProgress("Scanning for large files…")
        roots.forEach { root ->
            walkFiles(root, maxDepth = 7) { f ->
                coroutineContext.ensureActive()
                if (!f.isFile) return@walkFiles
                val size = f.sizeSafe()
                if (size < minBytes) return@walkFiles
                val path = try { f.canonicalPath } catch (_: Exception) { f.absolutePath }
                if (!seen.add(path)) return@walkFiles
                out += LargeFileItem(path = path, name = f.name, sizeBytes = size)
            }
        }
        out.sortedByDescending { it.sizeBytes }.take(200)
    }

    suspend fun findDuplicates(
        onProgress: (String) -> Unit = {}
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val roots = userVisibleRoots()
        val candidates = mutableListOf<File>()
        onProgress("Indexing files for duplicate check…")
        roots.forEach { root ->
            walkFiles(root, maxDepth = 6) { f ->
                coroutineContext.ensureActive()
                if (f.isFile) {
                    val size = f.sizeSafe()
                    if (size >= 64 * 1024) candidates += f
                }
            }
        }
        // group by size first
        val bySize = candidates.groupBy { it.sizeSafe() }.filter { it.value.size > 1 && it.key > 0 }
        val groups = mutableListOf<DuplicateGroup>()
        var processed = 0
        val total = bySize.values.sumOf { it.size }
        for ((size, files) in bySize) {
            coroutineContext.ensureActive()
            // Stage 1: cheap prefix hash to discard most non-duplicates.
            val byPrefix = mutableMapOf<String, MutableList<File>>()
            for (f in files) {
                processed++
                if (processed % 10 == 0) onProgress("Hashing files ($processed/$total)…")
                val hash = StorageUtils.sha256Prefix(f) ?: continue
                byPrefix.getOrPut(hash) { mutableListOf() }.add(f)
            }
            // Stage 2: full-content hash so only files with identical content are grouped.
            val byHash = mutableMapOf<String, MutableList<File>>()
            for ((_, samePrefix) in byPrefix) {
                if (samePrefix.size < 2) continue
                for (f in samePrefix) {
                    coroutineContext.ensureActive()
                    val full = StorageUtils.sha256Full(f) ?: continue
                    byHash.getOrPut(full) { mutableListOf() }.add(f)
                }
            }
            for ((hash, dupes) in byHash) {
                if (dupes.size < 2) continue
                val items = dupes.map { f ->
                    JunkItem(
                        id = "DUP|$hash|${f.absolutePath}",
                        path = f.absolutePath,
                        name = f.name,
                        sizeBytes = size,
                        category = CleanCategory.TEMP_FILES,
                        isDirectory = false,
                        selectable = true,
                        selected = false
                    )
                }.sortedBy { it.path }
                // keep the first unchecked by default? we'll mark all but first selected=false (user reviews)
                val marked = items.mapIndexed { idx, item -> item.copy(selected = idx > 0) }
                groups += DuplicateGroup(hash = hash, sizeBytes = size, files = marked)
            }
        }
        groups.sortedByDescending { it.reclaimableBytes }.take(100)
    }

    suspend fun deleteItems(items: List<JunkItem>): Pair<Int, Long> = withContext(Dispatchers.IO) {
        var count = 0
        var freed = 0L
        for (item in items) {
            coroutineContext.ensureActive()
            val f = File(item.path)
            val size = if (f.exists()) (if (f.isDirectory) dirSize(f) else f.length()) else item.sizeBytes
            // Never deleteRecursively: a directory is only removed if it is still empty.
            val ok = runCatching { f.delete() }.getOrDefault(false)
            if (ok) {
                count++
                freed += size
            }
        }
        count to freed
    }

    suspend fun clearOwnCache(): Long = withContext(Dispatchers.IO) {
        val before = (dirSize(context.cacheDir) + dirSize(context.externalCacheDir) + dirSize(context.codeCacheDir))
        listOfNotNull(context.cacheDir, context.externalCacheDir, context.codeCacheDir).forEach { dir ->
            dir.safeListFiles().forEach { child -> runCatching { if (child.isDirectory) child.deleteRecursively() else child.delete() } }
        }
        val after = (dirSize(context.cacheDir) + dirSize(context.externalCacheDir) + dirSize(context.codeCacheDir))
        (before - after).coerceAtLeast(0L)
    }

    fun scanRoots(): List<File> {
        val roots = mutableListOf<File>()
        context.cacheDir?.let { roots += it }
        context.externalCacheDir?.let { roots += it }
        context.codeCacheDir?.let { roots += it }
        context.getExternalFilesDirs(null).filterNotNull().forEach { roots += it }
        // Also look at public app-specific external cache dirs
        context.externalCacheDirs?.filterNotNull()?.forEach { roots += it }
        return roots.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
            .filter { it.exists() }
    }

    fun userVisibleRoots(): List<File> {
        val roots = mutableListOf<File>()
        // app-specific external dirs (always accessible)
        context.getExternalFilesDirs(null).filterNotNull().forEach { r ->
            // go up to Android/data/<pkg>/.. parent gives /storage/emulated/0/Android/data ; better use the user's storage root via r.parentFile?.parentFile?.parentFile?.parentFile? no.
            roots += r
        }
        // common public dirs under primary external storage
        val primary = runCatching { android.os.Environment.getExternalStorageDirectory() }.getOrNull()
        if (primary != null && primary.exists()) {
            listOf("Download", "Downloads", "Documents", "Pictures", "Movies", "Music", "DCIM").forEach { name ->
                val f = File(primary, name)
                if (f.exists() && f.canRead()) roots += f
            }
        }
        // also the app-specific root itself
        context.externalCacheDir?.parentFile?.let { if (it.exists()) roots += it }
        return roots.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
            .filter { it.exists() && it.canRead() }
    }

    private fun walkFiles(root: File, maxDepth: Int, onFile: (File) -> Unit) {
        if (!root.exists()) return
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(root to 0)
        while (stack.isNotEmpty()) {
            val (cur, depth) = stack.removeLast()
            val children = cur.safeListFiles()
            for (child in children) {
                if (child.isDirectory) {
                    if (depth < maxDepth) stack.add(child to depth + 1)
                } else {
                    onFile(child)
                }
            }
        }
    }

    private fun walkDirsBottomUp(root: File, maxDepth: Int, onDir: (File) -> Unit) {
        if (!root.exists() || !root.isDirectory) return
        val dirs = mutableListOf<Pair<File, Int>>()
        val stack = ArrayDeque<Pair<File, Int>>()
        stack.add(root to 0)
        while (stack.isNotEmpty()) {
            val (cur, depth) = stack.removeLast()
            dirs += cur to depth
            if (depth < maxDepth) {
                cur.safeListFiles().filter { it.isDirectory }.forEach { stack.add(it to depth + 1) }
            }
        }
        dirs.sortedByDescending { it.second }.forEach { (d, _) -> onDir(d) }
    }

    fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val cur = stack.removeLast()
            val children = cur.safeListFiles()
            for (c in children) {
                if (c.isFile) total += c.sizeSafe() else stack.add(c)
            }
        }
        return total
    }
}
