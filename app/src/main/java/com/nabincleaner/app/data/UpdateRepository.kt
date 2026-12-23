package com.nabincleaner.app.data

import com.nabincleaner.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionName: String,
    val releaseUrl: String,
    val notes: String
)

/**
 * Checks the project's GitHub releases for a newer version.
 * Only real version releases (vX.Y.Z) are considered; the rolling "latest" build is a prerelease.
 */
class UpdateRepository {

    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        val releases = fetchReleases() ?: return@withContext null
        val current = parseVersion(BuildConfig.VERSION_NAME) ?: return@withContext null
        val newest = releases
            .filter { !it.draft && !it.prerelease }
            .mapNotNull { release ->
                val version = parseVersion(release.tag.removePrefix("v")) ?: return@mapNotNull null
                Triple(version, release, release.tag.removePrefix("v"))
            }
            .maxWithOrNull(Comparator { a, b -> compareVersions(a.first, b.first) })
            ?: return@withContext null

        if (compareVersions(newest.first, current) > 0) {
            UpdateInfo(
                versionName = newest.third,
                releaseUrl = newest.second.htmlUrl,
                notes = newest.second.body
            )
        } else null
    }

    private data class Release(
        val tag: String,
        val htmlUrl: String,
        val body: String,
        val draft: Boolean,
        val prerelease: Boolean
    )

    private fun fetchReleases(): List<Release>? = try {
        val conn = URL("https://api.github.com/repos/Nabinkdk7/nabin-cleaner/releases?per_page=30")
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "NabinCleaner")
        try {
            if (conn.responseCode == 200) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(text)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Release(
                        tag = o.optString("tag_name"),
                        htmlUrl = o.optString("html_url"),
                        body = o.optString("body"),
                        draft = o.optBoolean("draft"),
                        prerelease = o.optBoolean("prerelease")
                    )
                }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    } catch (_: Exception) {
        null
    }

    private fun parseVersion(raw: String): List<Int>? {
        val cleaned = raw.trim().removePrefix("v").substringBefore('-').substringBefore('+')
        if (cleaned.isBlank()) return null
        val parts = cleaned.split('.').map { it.toIntOrNull() ?: return null }
        return parts.ifEmpty { null }
    }

    private fun compareVersions(a: List<Int>, b: List<Int>): Int {
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }
}
