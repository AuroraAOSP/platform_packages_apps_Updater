/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.uwuaosp.updater.data.source.network

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.uwuaosp.updater.R
import org.uwuaosp.updater.deviceinfo.DeviceInfoUtils
import java.io.IOException
import java.util.concurrent.TimeUnit

class UpdatesNetworkDataSource(private val context: Context) {
    private val updateSource: String
        get() = context.getString(R.string.updater_server_url).trim()
            .ifEmpty { DeviceInfoUtils.updaterUri.trim() }

    fun hasConfiguredUpdateSource(): Boolean = updateSource.isNotEmpty()

    private val serverUrl: String
        get() {
            val base = updateSource
            require(base.startsWith("https://")) {
                "Update server URL must use HTTPS: $base"
            }
            return base
                .replace("{device}", DeviceInfoUtils.device)
                .replace("{type}", DeviceInfoUtils.releaseType.lowercase())
                .replace("{incr}", DeviceInfoUtils.buildVersionIncremental)
        }

    private val client = OkHttpClient.Builder()
        .callTimeout(10, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    @Serializable
    private data class ReleaseResponse(val version: String)

    fun fetchOfficialVersion(): String {
        val request = Request.Builder()
            .url(context.getString(R.string.official_release_url))
            .build()
        val body = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Unexpected HTTP status: ${response.code}")
            }
            response.body?.string() ?: throw IOException("Empty response body")
        }
        return Json { ignoreUnknownKeys = true }.decodeFromString<ReleaseResponse>(body).version
    }

    fun fetchUpdates(): List<NetworkUpdate> {
        val request = Request.Builder()
            .url(serverUrl)
            .build()

        val responseBody = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Unexpected HTTP status: ${response.code}")
            }

            response.body?.string() ?: throw IOException("Empty response body")
        }

        return Json.decodeFromString<List<NetworkUpdate>>(responseBody)
    }
}
