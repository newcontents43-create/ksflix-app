package com.krishna.ksflix.data.repository

import com.krishna.ksflix.data.config.ApiConfigManager
import com.krishna.ksflix.data.local.LocalDatabaseHelper
import com.krishna.ksflix.data.model.AuthResult
import com.krishna.ksflix.data.model.CastMember
import com.krishna.ksflix.data.model.EpisodeItem
import com.krishna.ksflix.data.model.HomeSection
import com.krishna.ksflix.data.model.LanguageOption
import com.krishna.ksflix.data.model.MediaDetail
import com.krishna.ksflix.data.model.MediaItem
import com.krishna.ksflix.data.model.ResolvedStream
import com.krishna.ksflix.data.model.SeasonGroup
import com.krishna.ksflix.data.model.StreamQualityOption
import com.krishna.ksflix.data.model.SubtitleTrack
import com.krishna.ksflix.data.remote.StreamApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MediaRepository(
    val client: StreamApiClient,
    val db: LocalDatabaseHelper,
    val config: ApiConfigManager
) {

    companion object {
        const val TAB_HOME = 1
        const val TAB_MOVIES = 2
        const val TAB_INDIAN_SERIES = 5
        const val TAB_ANIME = 8
        const val TAB_ASIAN_DRAMA = 18
        const val TAB_WESTERN_TV = 19
        const val TAB_KIDS = 23
    }

    suspend fun ensureSession() {
        // Connect your custom auth/session handshake here if required by your backend.
    }

    suspend fun getTabSections(tabId: Int = TAB_HOME, page: Int = 1): List<HomeSection> = withContext(Dispatchers.IO) {
        val res = client.request(
            method = "GET",
            endpoint = "/api/v1/catalog/tabs",
            params = mapOf("tabId" to tabId.toString(), "page" to page.toString())
        )
        val arr = res.optJSONObject("data")?.optJSONArray("sections")
            ?: res.optJSONArray("sections")
            ?: return@withContext emptyList()

        val sections = mutableListOf<HomeSection>()
        for (i in 0 until arr.length()) {
            val sec = arr.optJSONObject(i) ?: continue
            val title = sec.optString("title", "").trim()
            if (ContentSafetyFilter.isBlockedSectionTitle(title)) continue
            val items = parseMediaList(sec.optJSONArray("items"))
            if (items.isNotEmpty()) {
                sections.add(
                    HomeSection(
                        title = title.ifBlank { "Featured" },
                        type = sec.optString("type", "SUBJECTS_MOVIE"),
                        items = items
                    )
                )
            }
        }
        ContentSafetyFilter.filterSections(sections)
    }

    suspend fun getTrending(): List<MediaItem> = withContext(Dispatchers.IO) {
        val res = client.request("GET", "/api/v1/catalog/trending")
        val arr = res.optJSONObject("data")?.optJSONArray("items") ?: res.optJSONArray("items")
        ContentSafetyFilter.filterItems(parseMediaList(arr))
    }

    suspend fun getTopRankings(tabId: Int = 1): List<MediaItem> = withContext(Dispatchers.IO) {
        val res = client.request("GET", "/api/v1/catalog/rankings", params = mapOf("tabId" to tabId.toString()))
        val arr = res.optJSONObject("data")?.optJSONArray("items") ?: res.optJSONArray("items")
        ContentSafetyFilter.filterItems(parseMediaList(arr))
    }

    suspend fun search(keyword: String, page: Int = 1, subjectType: Int = 0): List<MediaItem> = withContext(Dispatchers.IO) {
        val clean = keyword.trim()
        if (clean.isBlank() || ContentSafetyFilter.isBlockedQuery(clean)) return@withContext emptyList()
        if (page == 1) db.addRecentSearch(clean)

        val res = client.request(
            method = "GET",
            endpoint = "/api/v1/catalog/search",
            params = mapOf(
                "q" to clean,
                "page" to page.toString(),
                "type" to subjectType.toString()
            )
        )
        val arr = res.optJSONObject("data")?.optJSONArray("items") ?: res.optJSONArray("items")
        ContentSafetyFilter.filterItems(parseMediaList(arr))
    }

    suspend fun getSearchSuggestions(): List<String> = withContext(Dispatchers.IO) {
        val res = client.request("GET", "/api/v1/catalog/suggestions")
        val arr = res.optJSONObject("data")?.optJSONArray("items") ?: res.optJSONArray("items")
            ?: return@withContext emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val word = when (val el = arr.opt(i)) {
                is String -> el
                is JSONObject -> el.optString("keyword", el.optString("title", ""))
                else -> ""
            }.trim()
            if (word.isNotBlank() && !ContentSafetyFilter.isBlockedQuery(word)) {
                out.add(word)
            }
        }
        out.distinct().take(15)
    }

    suspend fun filterCatalog(filters: Map<String, String>, page: Int = 1): List<MediaItem> = withContext(Dispatchers.IO) {
        val params = LinkedHashMap<String, String>()
        params.putAll(filters)
        params["page"] = page.toString()
        val res = client.request("GET", "/api/v1/catalog/filter", params = params)
        val arr = res.optJSONObject("data")?.optJSONArray("items") ?: res.optJSONArray("items")
        ContentSafetyFilter.filterItems(parseMediaList(arr))
    }

    suspend fun getDetail(subjectId: String): MediaDetail? = withContext(Dispatchers.IO) {
        val res = client.request("GET", "/api/v1/media/detail", params = mapOf("id" to subjectId))
        val data = res.optJSONObject("data") ?: return@withContext null
        val itemObj = data.optJSONObject("item") ?: data
        if (ContentSafetyFilter.isBlockedRaw(itemObj)) return@withContext null

        val item = parseMediaItem(itemObj) ?: return@withContext null

        val cast = mutableListOf<CastMember>()
        val castArr = data.optJSONArray("cast")
        if (castArr != null) {
            for (i in 0 until castArr.length()) {
                val c = castArr.optJSONObject(i) ?: continue
                val name = c.optString("name", "").trim()
                if (name.isNotBlank()) {
                    cast.add(
                        CastMember(
                            name = name,
                            role = c.optString("role", ""),
                            avatar = c.optString("avatar", "")
                        )
                    )
                }
            }
        }

        val languages = mutableListOf<LanguageOption>()
        val langArr = data.optJSONArray("languages")
        if (langArr != null) {
            for (i in 0 until langArr.length()) {
                val l = langArr.optJSONObject(i) ?: continue
                languages.add(
                    LanguageOption(
                        resourceId = l.optString("resourceId", "").ifBlank { null },
                        subjectId = l.optString("subjectId", subjectId),
                        name = l.optString("name", "Default"),
                        type = l.optString("type", "dub")
                    )
                )
            }
        }

        val seasons = mutableListOf<SeasonGroup>()
        val seasonsArr = data.optJSONArray("seasons")
        if (seasonsArr != null) {
            for (i in 0 until seasonsArr.length()) {
                val s = seasonsArr.optJSONObject(i) ?: continue
                val seNum = s.optInt("seasonNumber", i + 1)
                val epsArr = s.optJSONArray("episodes")
                val eps = mutableListOf<EpisodeItem>()
                if (epsArr != null) {
                    for (j in 0 until epsArr.length()) {
                        val e = epsArr.optJSONObject(j) ?: continue
                        val epNum = e.optInt("episode", j + 1)
                        eps.add(
                            EpisodeItem(
                                season = seNum,
                                episode = epNum,
                                title = e.optString("title", "Episode $epNum"),
                                id = e.optString("id", "${subjectId}_${seNum}_${epNum}"),
                                thumbnail = e.optString("thumbnail", "")
                            )
                        )
                    }
                }
                if (eps.isNotEmpty()) seasons.add(SeasonGroup(seNum, eps))
            }
        }

        val recs = ContentSafetyFilter.filterItems(parseMediaList(data.optJSONArray("recommendations")))
        MediaDetail(
            item = item,
            cast = cast,
            languages = languages,
            seasons = seasons,
            recommendations = recs
        )
    }

    suspend fun resolveStream(
        subjectId: String,
        season: Int = 1,
        episode: Int = 1,
        preferredQuality: String = config.defaultQuality,
        resourceId: String? = null
    ): ResolvedStream = withContext(Dispatchers.IO) {
        val params = LinkedHashMap<String, String>().apply {
            put("id", subjectId)
            put("season", season.toString())
            put("episode", episode.toString())
            put("quality", preferredQuality)
            if (!resourceId.isNullOrBlank()) put("resourceId", resourceId)
        }
        val res = client.request("GET", "/api/v1/media/stream", params = params)
        val data = res.optJSONObject("data") ?: throw IllegalStateException("No stream data configured")

        val qualities = mutableListOf<StreamQualityOption>()
        val qArr = data.optJSONArray("qualities")
        if (qArr != null) {
            for (i in 0 until qArr.length()) {
                val q = qArr.optJSONObject(i) ?: continue
                val u = q.optString("url", "").trim()
                if (u.startsWith("http")) {
                    qualities.add(
                        StreamQualityOption(
                            url = u,
                            quality = q.optString("quality", "720p"),
                            signCookie = q.optString("cookie", ""),
                            codec = q.optString("codec", ""),
                            resourceId = q.optString("resourceId", ""),
                            durationSec = q.optInt("durationSec", 0)
                        )
                    )
                }
            }
        }

        val primaryUrl = data.optString("url", "").trim().ifBlank {
            qualities.firstOrNull()?.url.orEmpty()
        }
        if (!primaryUrl.startsWith("http")) {
            throw IllegalStateException("No playable stream returned by API")
        }
        if (qualities.isEmpty()) {
            qualities.add(StreamQualityOption(url = primaryUrl, quality = preferredQuality))
        }

        val subtitles = mutableListOf<SubtitleTrack>()
        val subArr = data.optJSONArray("subtitles")
        if (subArr != null) {
            for (i in 0 until subArr.length()) {
                val s = subArr.optJSONObject(i) ?: continue
                val u = s.optString("url", "").trim()
                if (u.startsWith("http")) {
                    subtitles.add(
                        SubtitleTrack(
                            url = u,
                            language = s.optString("language", "Subtitle"),
                            langCode = s.optString("langCode", "")
                        )
                    )
                }
            }
        }

        val cookie = data.optString("cookie", "")
        val referer = data.optString("referer", "")
        val userAgent = data.optString("userAgent", StreamApiClient.DEFAULT_USER_AGENT)
        val headers = LinkedHashMap<String, String>().apply {
            put("User-Agent", userAgent)
            if (cookie.isNotBlank()) put("Cookie", cookie)
            if (referer.isNotBlank()) put("Referer", referer)
        }

        val lower = primaryUrl.lowercase()
        ResolvedStream(
            url = primaryUrl,
            cookie = cookie,
            referer = referer,
            userAgent = userAgent,
            headers = headers,
            isHls = lower.contains(".m3u8"),
            isDash = lower.contains(".mpd"),
            durationSec = data.optInt("durationSec", 0),
            qualities = qualities,
            subtitles = subtitles,
            streamId = data.optString("streamId", "${subjectId}_${season}_${episode}"),
            season = season,
            episode = episode
        )
    }

    suspend fun searchSubtitles(query: String): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val res = client.request("GET", "/api/v1/subtitles/search", params = mapOf("q" to clean))
        val arr = res.optJSONObject("data")?.optJSONArray("items") ?: res.optJSONArray("items")
            ?: return@withContext emptyList()
        val out = mutableListOf<SubtitleTrack>()
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val u = s.optString("url", "").trim()
            if (u.startsWith("http")) {
                out.add(
                    SubtitleTrack(
                        url = u,
                        language = s.optString("language", "Subtitle"),
                        langCode = s.optString("langCode", "")
                    )
                )
            }
        }
        out
    }

    suspend fun requestOtp(account: String, type: Int = 1): AuthResult = withContext(Dispatchers.IO) {
        val res = client.request(
            "POST",
            "/api/v1/auth/otp",
            bodyJson = JSONObject().put("account", account).put("type", type)
        )
        AuthResult(success = res.optInt("code", -1) == 0, message = res.optString("msg", "Request sent"))
    }

    suspend fun login(account: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val res = client.request(
            "POST",
            "/api/v1/auth/login",
            bodyJson = JSONObject().put("account", account).put("password", password)
        )
        val data = res.optJSONObject("data")
        val token = data?.optString("token", "").orEmpty()
        val uid = data?.optString("userId", "").orEmpty()
        if (res.optInt("code", -1) == 0 && token.isNotBlank()) {
            config.updateSession(token = token, uid = uid, guest = false, name = account)
            AuthResult(success = true, message = "Logged in", token = token, userId = uid)
        } else {
            AuthResult(success = false, message = res.optString("msg", "Login failed"))
        }
    }

    suspend fun register(account: String, password: String, otp: String): AuthResult = withContext(Dispatchers.IO) {
        val res = client.request(
            "POST",
            "/api/v1/auth/register",
            bodyJson = JSONObject().put("account", account).put("password", password).put("otp", otp)
        )
        val data = res.optJSONObject("data")
        val token = data?.optString("token", "").orEmpty()
        val uid = data?.optString("userId", "").orEmpty()
        if (res.optInt("code", -1) == 0 && token.isNotBlank()) {
            config.updateSession(token = token, uid = uid, guest = false, name = account)
            AuthResult(success = true, message = "Registered", token = token, userId = uid)
        } else {
            AuthResult(success = false, message = res.optString("msg", "Registration failed"))
        }
    }

    fun logout() {
        config.resetToGuest()
    }

    private fun parseMediaList(arr: JSONArray?): List<MediaItem> {
        if (arr == null) return emptyList()
        val out = mutableListOf<MediaItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (ContentSafetyFilter.isBlockedRaw(obj)) continue
            parseMediaItem(obj)?.let { out.add(it) }
        }
        return out
    }

    private fun parseMediaItem(obj: JSONObject): MediaItem? {
        val id = obj.optString("subjectId", obj.optString("id", "")).trim()
        val title = obj.optString("title", obj.optString("name", "")).trim()
        if (id.isBlank() || title.isBlank()) return null
        return MediaItem(
            subjectId = id,
            title = title,
            poster = obj.optString("poster", obj.optString("cover", "")),
            score = obj.optString("score", "N/A").ifBlank { "N/A" },
            releaseYear = obj.optString("releaseYear", obj.optString("year", "N/A")).ifBlank { "N/A" },
            subjectType = obj.optInt("subjectType", 1),
            runtime = obj.optString("runtime", ""),
            description = obj.optString("description", ""),
            actionType = obj.optString("actionType", "movie"),
            categoryId = obj.optString("categoryId", "").ifBlank { null },
            isFavorite = db.isInWatchlist(id)
        )
    }
}
