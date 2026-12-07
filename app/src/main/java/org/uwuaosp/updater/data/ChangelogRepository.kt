/*
 * SPDX-FileCopyrightText: The uwuAOSP Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.uwuaosp.updater.data

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

internal data class ChangelogDocument(val lines: List<String>, val stale: Boolean = false)

internal class ChangelogRepository(cacheDir: File) {
    private val directory = File(cacheDir, "changelog")

    suspend fun load(version: String, chinese: Boolean): ChangelogDocument? = withContext(Dispatchers.IO) {
        if (!versionPattern.matches(version)) return@withContext null
        val languages = if (chinese) listOf("zh-CN", "en") else listOf("en", "zh-CN")
        val cache = AtomicFile(File(directory, "${languages.first()}.md"))
        try {
            for (language in languages) {
                val markdown = fetch(version, language) ?: continue
                val document = parse(markdown, version)
                if (directory.mkdirs() || directory.isDirectory) {
                    runCatching {
                        val output = cache.startWrite()
                        try {
                            output.write(markdown.encodeToByteArray())
                            cache.finishWrite(output)
                        } catch (error: IOException) {
                            cache.failWrite(output)
                            throw error
                        }
                    }
                }
                return@withContext document
            }
            null
        } catch (error: IOException) {
            runCatching { parse(cache.readFully().decodeToString(), version).copy(stale = true) }
                .getOrElse { throw error }
        }
    }

    private fun fetch(version: String, language: String): String? {
        val request = Request.Builder()
            .url("https://raw.githubusercontent.com/uwuAOSP/changelog/main/releases/$version/$language.md")
            .build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 404) return@use null
            if (!response.isSuccessful) throw IOException("Changelog HTTP ${response.code}")
            val source = response.body?.source() ?: throw IOException("Empty changelog response")
            if (source.request(256 * 1024L + 1)) throw IOException("Changelog too large")
            source.buffer.readUtf8()
        }
    }

    private fun parse(markdown: String, version: String): ChangelogDocument {
        val metadata = frontmatter.find(markdown) ?: throw IOException("Missing changelog metadata")
        val documentVersion = versionField.find(metadata.groupValues[1])?.groupValues?.get(1)
        if (documentVersion != version) throw IOException("Changelog version mismatch")
        val lines = markdown.substring(metadata.range.last + 1)
            .replace(htmlComment, "").lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) throw IOException("Empty changelog")
        return ChangelogDocument(lines)
    }

    private companion object {
        val versionPattern = Regex("[0-9]{1,4}\\.[0-9]{1,4}\\.[0-9]{3,8}")
        val frontmatter = Regex("\\A\\uFEFF?---\\r?\\n([\\s\\S]*?)\\r?\\n---(?:\\r?\\n|$)")
        val versionField = Regex("(?m)^version:[ \\t]*\"?([0-9.]+)\"?[ \\t]*\\r?$")
        val htmlComment = Regex("<!--[\\s\\S]*?-->")
        val client = OkHttpClient.Builder().callTimeout(6, TimeUnit.SECONDS)
            .followRedirects(false).build()
    }
}
