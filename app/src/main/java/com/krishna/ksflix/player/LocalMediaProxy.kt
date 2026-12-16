package com.krishna.ksflix.player

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LocalMediaProxy(private val okHttpClient: OkHttpClient) {

    data class StreamSession(
        val headers: Map<String, String>
    )

    private val running = AtomicBoolean(false)
    private val sessions = ConcurrentHashMap<String, StreamSession>()
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null

    val port: Int
        get() = serverSocket?.localPort ?: -1

    fun start(): Int {
        if (running.get() && port > 0) return port
        val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        running.set(true)
        val pool = Executors.newCachedThreadPool()
        executor = pool

        pool.execute {
            while (running.get() && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    pool.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
        return socket.localPort
    }

    fun registerSession(headers: Map<String, String>): String {
        val id = UUID.randomUUID().toString().replace("-", "").take(12)
        sessions[id] = StreamSession(headers)
        return id
    }

    fun buildHlsProxyUrl(sessionId: String, remoteUrl: String): String {
        val p = start()
        val enc = URLEncoder.encode(remoteUrl, "UTF-8")
        return "http://127.0.0.1:$p/hls?sid=$sessionId&u=$enc"
    }

    fun buildSubtitleProxyUrl(remoteUrl: String, headers: Map<String, String> = emptyMap()): String {
        val p = start()
        val sid = registerSession(headers)
        val enc = URLEncoder.encode(remoteUrl, "UTF-8")
        return "http://127.0.0.1:$p/sub?sid=$sid&u=$enc"
    }

    fun stop() {
        running.set(false)
        sessions.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { executor?.shutdownNow() }
        executor = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 20_000
                val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return

                val method = parts[0].uppercase()
                val fullPath = parts[1]
                val clientHeaders = LinkedHashMap<String, String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        clientHeaders[line.substring(0, idx).trim().lowercase()] =
                            line.substring(idx + 1).trim()
                    }
                }

                val path = fullPath.substringBefore("?")
                val query = parseQuery(fullPath.substringAfter("?", ""))
                val sid = query["sid"].orEmpty()
                val targetUrl = query["u"].orEmpty()
                val out = s.getOutputStream()

                if (targetUrl.isBlank()) {
                    writeSimpleResponse(out, 400, "text/plain", "Missing target url".toByteArray())
                    return
                }

                val sessionHeaders = sessions[sid]?.headers.orEmpty()

                when (path) {
                    "/hls" -> serveHlsPlaylist(out, sid, targetUrl, sessionHeaders)
                    "/seg" -> serveSegment(out, method, targetUrl, sessionHeaders, clientHeaders)
                    "/sub" -> serveSubtitle(out, targetUrl, sessionHeaders)
                    else -> writeSimpleResponse(out, 404, "text/plain", "Not found".toByteArray())
                }
            }
        }
    }

    private fun serveHlsPlaylist(
        out: OutputStream,
        sid: String,
        targetUrl: String,
        sessionHeaders: Map<String, String>
    ) {
        val reqBuilder = Request.Builder().url(targetUrl).get()
        applyHeaders(reqBuilder, targetUrl, sessionHeaders)

        okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                writeSimpleResponse(out, resp.code, "text/plain", "Upstream HTTP ${resp.code}".toByteArray())
                return
            }
            val finalBaseUrl = resp.request.url.toString()
            val bodyText = resp.body?.string().orEmpty()
            val rewritten = rewriteM3u8(bodyText, finalBaseUrl, sid)
            writeSimpleResponse(
                out,
                200,
                "application/vnd.apple.mpegurl; charset=utf-8",
                rewritten.toByteArray(Charsets.UTF_8)
            )
        }
    }

    private fun rewriteM3u8(content: String, baseUrl: String, sid: String): String {
        val baseUri = runCatching { URI(baseUrl) }.getOrNull()
        val uriAttrRegex = Regex("""URI="([^"]+)"""")

        fun toProxy(raw: String): String {
            val resolved = runCatching {
                if (raw.startsWith("http://") || raw.startsWith("https://")) raw
                else baseUri?.resolve(raw)?.toString() ?: raw
            }.getOrDefault(raw)
            val enc = URLEncoder.encode(resolved, "UTF-8")
            val route = if (resolved.lowercase().substringBefore("?").endsWith(".m3u8")) "/hls" else "/seg"
            return "http://127.0.0.1:$port$route?sid=$sid&u=$enc"
        }

        return content.lines().joinToString("\n") { line ->
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> line
                trimmed.startsWith("#") -> {
                    if (trimmed.contains("URI=\"")) {
                        uriAttrRegex.replace(line) { m ->
                            val orig = m.groupValues[1]
                            """URI="${toProxy(orig)}""""
                        }
                    } else {
                        line
                    }
                }
                else -> toProxy(trimmed)
            }
        }
    }

    private fun serveSegment(
        out: OutputStream,
        method: String,
        targetUrl: String,
        sessionHeaders: Map<String, String>,
        clientHeaders: Map<String, String>
    ) {
        val reqBuilder = Request.Builder().url(targetUrl)
        if (method == "HEAD") reqBuilder.head() else reqBuilder.get()
        applyHeaders(reqBuilder, targetUrl, sessionHeaders)
        clientHeaders["range"]?.let { reqBuilder.header("Range", it) }

        okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val statusMsg = if (resp.code == 206) "Partial Content" else if (resp.code == 200) "OK" else "Error"
            val contentType = resp.header("Content-Type") ?: "application/octet-stream"
            val contentLength = resp.header("Content-Length")
            val contentRange = resp.header("Content-Range")
            val acceptRanges = resp.header("Accept-Ranges") ?: "bytes"

            val sb = StringBuilder()
            sb.append("HTTP/1.1 ${resp.code} $statusMsg\r\n")
            sb.append("Content-Type: $contentType\r\n")
            sb.append("Accept-Ranges: $acceptRanges\r\n")
            if (!contentLength.isNullOrBlank()) sb.append("Content-Length: $contentLength\r\n")
            if (!contentRange.isNullOrBlank()) sb.append("Content-Range: $contentRange\r\n")
            sb.append("Connection: close\r\n\r\n")
            out.write(sb.toString().toByteArray(Charsets.US_ASCII))

            if (method != "HEAD") {
                resp.body?.byteStream()?.use { input ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                }
            }
            out.flush()
        }
    }

    private fun serveSubtitle(
        out: OutputStream,
        targetUrl: String,
        sessionHeaders: Map<String, String>
    ) {
        val reqBuilder = Request.Builder().url(targetUrl).get()
            .header("User-Agent", sessionHeaders["User-Agent"] ?: "ExoPlayerLib/2.19.1")
        sessionHeaders["Cookie"]?.takeIf { it.isNotBlank() }?.let {
            if (!targetUrl.contains("sign=", ignoreCase = true)) reqBuilder.header("Cookie", it)
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                writeSimpleResponse(out, resp.code, "text/plain", "Subtitle HTTP ${resp.code}".toByteArray())
                return
            }
            val rawText = resp.body?.string().orEmpty()
            val vtt = convertSrtToVtt(rawText)
            writeSimpleResponse(out, 200, "text/vtt; charset=utf-8", vtt.toByteArray(Charsets.UTF_8))
        }
    }

    private fun convertSrtToVtt(raw: String): String {
        val cleaned = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n").trim()
        if (cleaned.startsWith("WEBVTT")) return cleaned

        val timeRegex = Regex("""(\d{1,2}:\d{2}:\d{2}),(\d{3})""")
        val shortTimeRegex = Regex("""(\d{2}:\d{2}),(\d{3})""")
        val converted = cleaned
            .replace(timeRegex, "$1.$2")
            .replace(shortTimeRegex, "$1.$2")

        return "WEBVTT\n\n$converted\n"
    }

    private fun applyHeaders(
        builder: Request.Builder,
        targetUrl: String,
        sessionHeaders: Map<String, String>
    ) {
        val ua = sessionHeaders["User-Agent"] ?: "ExoPlayerLib/2.19.1"
        builder.header("User-Agent", ua)
        val cookie = sessionHeaders["Cookie"].orEmpty()
        if (cookie.isNotBlank() && !targetUrl.contains("sign=", ignoreCase = true)) {
            builder.header("Cookie", cookie)
        }
        val referer = sessionHeaders["Referer"].orEmpty()
        if (referer.isNotBlank()) {
            builder.header("Referer", referer)
        }
    }

    private fun writeSimpleResponse(out: OutputStream, code: Int, contentType: String, body: ByteArray) {
        val header = buildString {
            append("HTTP/1.1 $code ${if (code == 200) "OK" else "Error"}\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(body)
        out.flush()
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        query.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                map[k] = v
            }
        }
        return map
    }
}
