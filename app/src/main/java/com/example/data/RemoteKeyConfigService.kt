package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

interface RemoteKeyConfigService {
    suspend fun fetchLatestConfig(nowMs: Long = System.currentTimeMillis()): Result<RemoteKeyConfig>
}

class OkHttpRemoteKeyConfigService(
    private val rawJsonUrl: String = DEFAULT_RAW_JSON_URL,
    private val client: OkHttpClient = defaultClient(),
) : RemoteKeyConfigService {

    override suspend fun fetchLatestConfig(nowMs: Long): Result<RemoteKeyConfig> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cacheBustUrl = "$rawJsonUrl?t=$nowMs"
                val request = Request.Builder()
                    .url(cacheBustUrl)
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("HTTP ${response.code}")
                    }
                    val body = response.body?.string()?.trim().orEmpty()
                    if (body.isEmpty()) {
                        error("Empty response body")
                    }
                    parseConfigJson(body)
                }
            }
        }

    companion object {
        const val DEFAULT_RAW_JSON_URL =
            "https://raw.githubusercontent.com/TermuxTahmid191/app-access-key/b25d34f403dedea5e5c5cc0688172e19d833e5e9/key.json"
        const val TELEGRAM_URL = "https://t.me/elitex98"

        fun parseConfigJson(rawJson: String): RemoteKeyConfig {
            val json = JSONObject(rawJson)
            val fetchedKey = json.optString("key", "").trim()
            require(fetchedKey.isNotEmpty()) { "Remote key is empty" }
            val rawHours = json.opt("hours")?.toString()?.toIntOrNull() ?: 24
            val validHours = if (rawHours > 0) rawHours else 24
            return RemoteKeyConfig(key = fetchedKey, hours = validHours)
        }

        private fun defaultClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .callTimeout(6, TimeUnit.SECONDS)
                .build()
    }
}
