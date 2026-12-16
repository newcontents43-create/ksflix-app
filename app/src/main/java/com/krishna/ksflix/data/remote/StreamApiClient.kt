package com.krishna.ksflix.data.remote

import android.util.Base64
import com.krishna.ksflix.data.config.ApiConfigManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

class StreamApiClient(val config: ApiConfigManager) {

    companion object {
        private val JSON_MEDIA_TYPE = "application/json;charset=UTF-8".toMediaType()
        const val DEFAULT_USER_AGENT = "ExoPlayerLib/2.18.7"
        private const val GATEWAY_SECRET_ONLINE = "76iRl07s0xSN9jqmEWAt79EBJZulIQIsV64FZr2O"
        private const val STOCK_CERT_SHA256 = "03d4b741632d136bc23e2de4c6adcdb7712f1980b619c183221801730bbd0410"
        private const val BUILD_TAG_SALT = "oneroom"
        private const val SIGNATURE_BODY_MAX_BYTES = 102400
        private val RETRY_STATUS_CODES = setOf(403, 406, 407, 429, 500, 502, 503, 504)

        fun md5Hex(data: String): String {
            if (data.isEmpty()) return ""
            return md5Hex(data.toByteArray(Charsets.UTF_8))
        }

        fun md5Hex(bytes: ByteArray): String {
            if (bytes.isEmpty()) return ""
            val digest = MessageDigest.getInstance("MD5").digest(bytes)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(String.format("%02x", b))
            }
            return sb.toString()
        }

        private fun randomHex(len: Int): String {
            val chars = "0123456789abcdef"
            return buildString(len) {
                repeat(len) { append(chars[Random.nextInt(chars.length)]) }
            }
        }
    }

    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    @Volatile
    private var activeHostIdx: Int = 0

    @Volatile
    var activeBaseUrl: String = config.getHostPool().firstOrNull().orEmpty()
        private set

    private val spoofedIp: String = run {
        val prefixes = listOf(
            "103.241", "49.36", "117.195", "106.198", "122.162",
            "157.32", "182.70", "103.58", "27.60", "59.90"
        )
        val p = prefixes[Random.nextInt(prefixes.size)]
        "$p.${Random.nextInt(1, 254)}.${Random.nextInt(1, 254)}"
    }

    private val deviceOsVersion: String
    private val deviceBuildId: String
    private val deviceModel: String
    private val deviceBrand: String
    private val deviceVersionCode: Int
    private val deviceId: String
    private val deviceGaid: String
    private val deviceNet: String
    private val deviceTimezone: String

    init {
        val androidVersions = listOf(
            "10" to "QP1A.191005.007.A3",
            "11" to "RP1A.200720.011",
            "12" to "S1B.220414.015",
            "13" to "TQ2A.230405.003"
        )
        val devices = listOf(
            "23078RKD5C" to "Redmi",
            "2201117TY" to "Redmi",
            "22101316G" to "Redmi",
            "21121210G" to "Redmi",
            "M2012K11AG" to "Redmi"
        )
        val versionCodes = listOf(50020117, 50020118, 50020119, 50020120, 50020121)
        val nets = listOf("NETWORK_WIFI", "NETWORK_MOBILE")

        val osPair = androidVersions[Random.nextInt(androidVersions.size)]
        val devPair = devices[Random.nextInt(devices.size)]
        deviceOsVersion = osPair.first
        deviceBuildId = osPair.second
        deviceModel = devPair.first
        deviceBrand = devPair.second
        deviceVersionCode = versionCodes[Random.nextInt(versionCodes.size)]
        deviceId = randomHex(32)
        deviceGaid = "${randomHex(8)}-${randomHex(4)}-${randomHex(4)}-${randomHex(4)}-${randomHex(12)}"
        deviceNet = nets[Random.nextInt(nets.size)]
        deviceTimezone = "Asia/Kolkata"
    }

    private val cronetUserAgent: String
        get() = "com.community.oneroom/$deviceVersionCode (Linux; U; Android $deviceOsVersion; en_US; $deviceModel; Build/$deviceBuildId; Cronet/135.0.7012.3)"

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

    private fun generateClientToken(ts: Long): String {
        val s = ts.toString()
        return "$s,${md5Hex(s.reversed())}"
    }

    private fun generateXClientBuild(ts: Long): String {
        val randPart = Random.nextInt(0, 1000)
        val stamp = "${ts / 1000}${String.format("%03d", ts % 1000)}000$randPart"
        val tagHash = md5Hex("$STOCK_CERT_SHA256$BUILD_TAG_SALT$stamp")
        return "$stamp.$tagHash"
    }

    private fun buildClientInfoJson(buildTag: String): String {
        return JSONObject().apply {
            put("package_name", "com.community.oneroom")
            put("version_name", "4.0.01.0813.03")
            put("version_code", deviceVersionCode)
            put("os", "android")
            put("os_version", deviceOsVersion)
            put("install_ch", "ps")
            put("device_id", deviceId)
            put("install_store", "ps")
            put("gaid", deviceGaid)
            put("brand", deviceBrand)
            put("model", deviceModel)
            put("system_language", "en")
            put("net", deviceNet)
            put("region", "US")
            put("timezone", deviceTimezone)
            put("sp_code", "40401")
            put("X-Play-Mode", "2")
            put("X-Client-Build", buildTag)
        }.toString()
    }

    private fun generateTrSignature(
        method: String,
        path: String,
        sortedParams: List<Pair<String, String>>,
        bodyBytes: ByteArray,
        timestamp: Long
    ): String {
        val resource = if (sortedParams.isNotEmpty()) {
            val qs = sortedParams.joinToString("&") { "${it.first}=${it.second}" }
            "$path?$qs"
        } else {
            path
        }

        val bodyMd5 = if (bodyBytes.isNotEmpty()) {
            val slice = if (bodyBytes.size > SIGNATURE_BODY_MAX_BYTES) {
                bodyBytes.copyOfRange(0, SIGNATURE_BODY_MAX_BYTES)
            } else {
                bodyBytes
            }
            md5Hex(slice)
        } else {
            ""
        }

        val contentLength = if (bodyBytes.isNotEmpty()) bodyBytes.size.toString() else ""
        val canonical = listOf(
            method.uppercase(),
            "application/json",
            "application/json;charset=UTF-8",
            contentLength,
            timestamp.toString(),
            bodyMd5,
            resource
        ).joinToString("\n")

        val keyBytes = Base64.decode(GATEWAY_SECRET_ONLINE, Base64.DEFAULT)
        val mac = Mac.getInstance("HmacMD5")
        mac.init(SecretKeySpec(keyBytes, "HmacMD5"))
        val digest = mac.doFinal(canonical.toByteArray(Charsets.UTF_8))
        val sigB64 = Base64.encodeToString(digest, Base64.NO_WRAP)
        return "$timestamp|2|$sigB64"
    }

    private fun executeSingle(
        baseUrl: String,
        method: String,
        path: String,
        params: Map<String, String>,
        bodyBytes: ByteArray,
        extraHeaders: Map<String, String>
    ): Pair<Int, Pair<String, String?>> {
        val parsedBase = baseUrl.toHttpUrlOrNull() ?: return 500 to ("" to null)
        val reqParams = LinkedHashMap<String, String>(params)
        if (!reqParams.containsKey("host")) {
            reqParams["host"] = parsedBase.host
        }
        val sortedParams = reqParams.entries.sortedBy { it.key }.map { it.key to it.value }

        val urlBuilder = parsedBase.newBuilder()
        path.trimStart('/').split('/').filter { it.isNotEmpty() }.forEach { seg ->
            urlBuilder.addPathSegment(seg)
        }
        sortedParams.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val ts = System.currentTimeMillis()
        val buildTag = generateXClientBuild(ts)
        val sig = generateTrSignature(method, path, sortedParams, bodyBytes, ts)

        val headers = LinkedHashMap<String, String>().apply {
            put("User-Agent", cronetUserAgent)
            put("Accept", "application/json")
            put("Content-Type", "application/json;charset=UTF-8")
            put("X-M-Version", "4.0.01.0813.03")
            put("Referer", "$baseUrl/")
            put("X-Sign-Version", "2.0")
            put("X-Client-Token", generateClientToken(ts))
            put("X-Client-Build", buildTag)
            put("X-Client-Info", buildClientInfoJson(buildTag))
            put("X-Client-Status", "0")
            put("X-Play-Mode", "2")
            put("X-Forwarded-For", spoofedIp)
            put("appid", "4U01pxRu278GqCZKY9")
            put("region", "IN")
            put("lang", "en")
            put("os", "android")
            put("X-Timestamp", ts.toString())
            put("x-tr-signature", sig)
            val token = config.authToken
            if (token.isNotBlank()) {
                put("Authorization", "Bearer $token")
            }
            extraHeaders.forEach { (k, v) -> put(k, v) }
        }

        val reqBuilder = Request.Builder().url(urlBuilder.build())
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }

        val upper = method.uppercase()
        if (upper == "POST" || upper == "PUT" || upper == "PATCH") {
            reqBuilder.method(upper, bodyBytes.toRequestBody(JSON_MEDIA_TYPE))
        } else {
            reqBuilder.method(upper, null)
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val xUser = resp.header("x-user")
            val text = resp.body?.string().orEmpty()
            return resp.code to (text to xUser)
        }
    }

    suspend fun visitorLogin(): Boolean {
        val res = request(
            method = "POST",
            endpoint = "/wefeed-mobile-bff/user-api/visitor-login",
            bodyJson = JSONObject(),
            retriedAuth = true
        )
        val data = res.optJSONObject("data") ?: return false
        val token = data.optString("token", "").trim()
        val uid = data.optString("userId", data.optString("uid", "")).trim()
        if (res.optInt("code", -1) == 0 && token.isNotBlank()) {
            config.updateSession(token = token, uid = uid.ifBlank { null }, guest = true)
            return true
        }
        return false
    }

    suspend fun request(
        method: String,
        endpoint: String,
        params: Map<String, String> = emptyMap(),
        bodyJson: JSONObject? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        retriedAuth: Boolean = false
    ): JSONObject = withContext(Dispatchers.IO) {
        val hosts = config.getHostPool().filter { it.startsWith("http://") || it.startsWith("https://") }
        if (hosts.isEmpty()) {
            return@withContext JSONObject().put("code", 500).put("msg", "API base URL not configured")
        }

        val cleanPath = if (endpoint.startsWith("/")) endpoint else "/$endpoint"
        if (config.authToken.isBlank() && !retriedAuth && !cleanPath.contains("visitor-login")) {
            visitorLogin()
        }
        val bodyBytes = bodyJson?.toString()?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
        val startIdx = activeHostIdx % hosts.size
        var lastCode = 500
        var lastText = ""
        var lastError = "Network error"

        for (offset in hosts.indices) {
            val idx = (startIdx + offset) % hosts.size
            val baseUrl = hosts[idx]
            try {
                var (code, payload) = executeSingle(baseUrl, method, cleanPath, params, bodyBytes, extraHeaders)
                var (text, xUser) = payload

                // Smart path healing on 404
                if (code == 404 || text.contains("404 page not found", ignoreCase = true)) {
                    val altPath = if (cleanPath.contains("/wefeed-mobile-bff")) {
                        cleanPath.replace("/wefeed-mobile-bff", "")
                    } else {
                        "/wefeed-mobile-bff$cleanPath"
                    }
                    if (altPath.isNotBlank()) {
                        val altRes = executeSingle(baseUrl, method, altPath, params, bodyBytes, extraHeaders)
                        code = altRes.first
                        text = altRes.second.first
                        if (altRes.second.second != null) xUser = altRes.second.second
                    }
                }

                // Dynamic token refresh via x-user header
                if (!xUser.isNullOrBlank()) {
                    runCatching {
                        val uObj = JSONObject(xUser)
                        val tok = uObj.optString("token", "").trim()
                        val uid = uObj.optString("userId", "").trim()
                        if (tok.isNotBlank()) {
                            config.updateSession(token = tok, uid = uid.ifBlank { null })
                        }
                    }
                }

                lastCode = code
                lastText = text

                if (code in RETRY_STATUS_CODES) {
                    activeHostIdx = (idx + 1) % hosts.size
                    if (code == 429) delay(400L)
                    continue
                }

                activeHostIdx = idx
                activeBaseUrl = baseUrl
                break
            } catch (e: Exception) {
                lastError = e.message ?: "Host unreachable"
                activeHostIdx = (idx + 1) % hosts.size
            }
        }

        // Auto-refresh guest session once on 401/403
        if ((lastCode == 401 || lastCode == 403 || lastCode == 407) && config.isGuestMode && !retriedAuth && !cleanPath.contains("visitor-login")) {
            if (visitorLogin()) {
                return@withContext request(method, endpoint, params, bodyJson, extraHeaders, retriedAuth = true)
            }
        }

        if (lastText.isNotBlank()) {
            return@withContext runCatching { JSONObject(lastText) }.getOrElse {
                if (lastText.trim().equals("ok", ignoreCase = true)) {
                    JSONObject().put("code", 0).put("msg", "ok").put("data", JSONObject())
                } else {
                    JSONObject().put("code", 1).put("msg", "HTTP $lastCode").put("data", JSONObject())
                }
            }
        }

        JSONObject().put("code", 500).put("msg", lastError).put("data", JSONObject())
    }
}
