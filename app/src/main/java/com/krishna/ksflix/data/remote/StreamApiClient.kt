package com.krishna.ksflix.data.remote

import com.krishna.ksflix.data.config.ApiConfigManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class StreamApiClient(val config: ApiConfigManager) {

    companion object {
        private val JSON_MEDIA_TYPE = "application/json;charset=UTF-8".toMediaType()
        const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36"
    }

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    @Volatile
    var activeBaseUrl: String = config.getHostPool().firstOrNull().orEmpty()
        private set

    private val memoryCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val existing = cookieStore.getOrPut(url.host) { mutableListOf() }
            synchronized(existing) {
                cookies.forEach { newCookie ->
                    existing.removeAll { it.name == newCookie.name }
                    existing.add(newCookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val existing = cookieStore[url.host] ?: return emptyList()
            val now = System.currentTimeMillis()
            synchronized(existing) {
                existing.removeAll { it.expiresAt < now }
                return existing.toList()
            }
        }
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(memoryCookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun request(
        method: String,
        endpoint: String,
        params: Map<String, String> = emptyMap(),
        bodyJson: JSONObject? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): JSONObject = withContext(Dispatchers.IO) {
        val hosts = config.getHostPool().filter { it.startsWith("http://") || it.startsWith("https://") }
        if (hosts.isEmpty()) {
            return@withContext JSONObject().put("code", 500).put("msg", "API base URL not configured")
        }

        val cleanPath = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
        val bodyStr = bodyJson?.toString().orEmpty()
        var lastError = "Network error"

        for (baseUrl in hosts) {
            try {
                val parsedBase = baseUrl.toHttpUrlOrNull() ?: continue
                val urlBuilder = parsedBase.newBuilder()
                cleanPath.trimStart('/').split('/').filter { it.isNotEmpty() }.forEach { seg ->
                    urlBuilder.addPathSegment(seg)
                }
                params.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

                val reqBuilder = Request.Builder()
                    .url(urlBuilder.build())
                    .header("User-Agent", DEFAULT_USER_AGENT)
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json;charset=UTF-8")

                val token = config.authToken
                if (token.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                }
                extraHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }

                val upper = method.uppercase()
                if (upper == "POST" || upper == "PUT" || upper == "PATCH") {
                    reqBuilder.method(upper, bodyStr.toByteArray(Charsets.UTF_8).toRequestBody(JSON_MEDIA_TYPE))
                } else {
                    reqBuilder.method(upper, null)
                }

                okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    activeBaseUrl = baseUrl
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        return@withContext runCatching { JSONObject(text) }.getOrElse {
                            JSONObject().put("code", 0).put("data", JSONObject())
                        }
                    }
                    lastError = "HTTP ${resp.code}"
                }
            } catch (e: Exception) {
                lastError = e.message ?: "Host unreachable"
            }
        }

        JSONObject().put("code", 500).put("msg", lastError).put("data", JSONObject())
    }
}
