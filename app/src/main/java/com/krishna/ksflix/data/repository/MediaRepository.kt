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
        if (config.authToken.isBlank()) {
            client.visitorLogin()
        }
    }

    suspend fun getTabSections(tabId: Int = TAB_HOME, page: Int = 1): List<HomeSection> = withContext(Dispatchers.IO) {
        val res = client.request(
            method = "GET",
            endpoint = "/wefeed-mobile-bff/tab-operating",
            params = mapOf("tabId" to tabId.toString(), "page" to page.toString(), "pageSize" to "24")
        )
        val data = res.optJSONObject("data")
        val opList = data?.optJSONArray("items")
            ?: data?.optJSONArray("operatingList")
            ?: data?.optJSONArray("sections")
            ?: data?.optJSONArray("list")
            ?: res.optJSONArray("sections")

        val sections = mutableListOf<HomeSection>()
        if (opList != null) {
            for (i in 0 until opList.length()) {
                val sec = opList.optJSONObject(i) ?: continue
                val title = sec.optString("title", sec.optString("name", "")).trim()
                if (title.isNotBlank() && ContentSafetyFilter.isBlockedQuery(title)) continue
                val rawItems = sec.optJSONArray("subjects")
                    ?: sec.optJSONArray("items")
                    ?: sec.optJSONObject("banner")?.optJSONArray("items")
                    ?: sec.optJSONObject("banner")?.optJSONArray("banners")
                    ?: sec.optJSONArray("list")
                val items = parseMediaList(rawItems)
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
        }

        // Fallback to daily-movie-rec if operatingList is empty on page 1
        if (sections.isEmpty() && page == 1) {
            val fallbackItems = getTrending()
            if (fallbackItems.isNotEmpty()) {
                sections.add(HomeSection(title = "Trending Now", type = "SUBJECTS_MOVIE", items = fallbackItems))
            }
        }

        ContentSafetyFilter.filterSections(sections)
    }

    suspend fun getTrending(): List<MediaItem> = withContext(Dispatchers.IO) {
        val res = client.request(
            method = "POST",
            endpoint = "/subject-api/daily-movie-rec",
            bodyJson = JSONObject().put("page", 1).put("pageSize", 24)
        )
        val data = res.optJSONObject("data")
        val out = mutableListOf<MediaItem>()

        // search/v2 returns data.results[].subjects
        // Primary matches have blank title & topicType == "SUBJECT"; skip "Related Sports/Music/FightZone" junk groups
        val resultsArr = data?.optJSONArray("results")
        if (resultsArr != null) {
            for (i in 0 until resultsArr.length()) {
                val grp = resultsArr.optJSONObject(i) ?: continue
                val grpTitle = grp.optString("title", "").trim()
                val topicType = grp.optString("topicType", "").trim()
                if (grpTitle.startsWith("Related", ignoreCase = true)) continue
                if (topicType.isNotBlank() && !topicType.equals("SUBJECT", ignoreCase = true)) continue
                val subs = grp.optJSONArray("subjects") ?: grp.optJSONArray("items")
                out.addAll(parseMediaList(subs))
            }
            // Fallback only if primary group was completely empty
            if (out.isEmpty()) {
                for (i in 0 until resultsArr.length()) {
                    val grp = resultsArr.optJSONObject(i) ?: continue
                    val subs = grp.optJSONArray("subjects") ?: grp.optJSONArray("items")
                    out.addAll(parseMediaList(subs))
                    if (out.isNotEmpty()) break
                }
            }
        }

        if (out.isEmpty()) {
            val arr = data?.optJSONArray("items")
                ?: data?.optJSONArray("subjects")
                ?: data?.optJSONArray("list")
                ?: res.optJSONArray("items")
            out.addAll(parseMediaList(arr))
        }

        ContentSafetyFilter.filterItems(out.distinctBy { it.subjectId })
    }

    suspend fun getTopRankings(tabId: Int = 1): List<MediaItem> = withContext(Dispatchers.IO) {
        val res = client.request(
            method = "GET",
            endpoint = "/wefeed-mobile-bff/tab/ranking-list",
            params = mapOf("tabId" to tabId.toString(), "categoryType" to "all", "page" to "1", "perPage" to "20")
        )
        val data = res.optJSONObject("data")
        val arr = data?.optJSONArray("items")
            ?: data?.optJSONArray("subjects")
            ?: data?.optJSONArray("subjectList")
            ?: data?.optJSONArray("list")
        ContentSafetyFilter.filterItems(parseMediaList(arr))
    }

    suspend fun search(keyword: String, page: Int = 1, subjectType: Int = 0): List<MediaItem> = withContext(Dispatchers.IO) {
        val clean = keyword.trim()
        if (clean.isBlank() || ContentSafetyFilter.isBlockedQuery(clean)) return@withContext emptyList()
        if (page == 1) db.addRecentSearch(clean)

        val payload = JSONObject().apply {
            put("keyword", clean)
            put("page", page)
            put("perPage", 20)
            put("pageSize", 20)
            put("subjectType", subjectType)
            put("type", subjectType)
            put("q", clean)
        }

        var res = client.request(
            method = "POST",
            endpoint = "/wefeed-mobile-bff/subject-api/search/v2",
            bodyJson = payload
        )
        if (res.optInt("code", -1) != 0) {
            res = client.request(
                method = "POST",
                endpoint = "/wefeed-mobile-bff/subject-api/search",
                bodyJson = payload
            )
        }

        val data = res.optJSONObject("data")
        val out = mutableListOf<MediaItem>()

        // search/v2 returns data.results[].subjects
        val resultsArr = data?.optJSONArray("results")
        if (resultsArr != null) {
            for (i in 0 until resultsArr.length()) {
                val grp = resultsArr.optJSONObject(i) ?: continue
                val grpTitle = grp.optString("title", "").trim()
                val topicType = grp.optString("topicType", "").trim()
                if (grpTitle.startsWith("Related", ignoreCase = true)) continue
                if (topicType.isNotBlank() && !topicType.equals("SUBJECT", ignoreCase = true)) continue
                val subs = grp.optJSONArray("subjects") ?: grp.optJSONArray("items")
                out.addAll(parseMediaList(subs))
            }
            if (out.isEmpty()) {
                for (i in 0 until resultsArr.length()) {
                    val grp = resultsArr.optJSONObject(i) ?: continue
                    val subs = grp.optJSONArray("subjects") ?: grp.optJSONArray("items")
                    out.addAll(parseMediaList(subs))
                    if (out.isNotEmpty()) break
                }
            }
        }

        if (out.isEmpty()) {
            val arr = data?.optJSONArray("items")
                ?: data?.optJSONArray("subjects")
                ?: data?.optJSONArray("list")
                ?: res.optJSONArray("items")
            out.addAll(parseMediaList(arr))
        }

        ContentSafetyFilter.filterItems(out.distinctBy { it.subjectId })
    }

    suspend fun getSearchSuggestions(): List<String> = withContext(Dispatchers.IO) {
        val res = client.request(
            method = "GET",
            endpoint = "/wefeed-mobile-bff/subject-api/search-rank",
            params = mapOf("page" to "1", "pageSize" to "12")
        )
        val data = res.optJSONObject("data")
        val arr = data?.optJSONArray("everyoneSearch")
            ?: data?.optJSONArray("items")
            ?: data?.optJSONArray("list")
            ?: return@withContext emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val word = when (val el = arr.opt(i)) {
                is String -> el
                is JSONObject -> el.optString("title", el.optString("keyword", el.optString("word", "")))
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
        params["pageSize"] = "24"
        val res = client.request("GET", "/wefeed-mobile-bff/subject-api/filter-items", params = params)
        val data = res.optJSONObject("data")
        val arr = data?.optJSONArray("items")
            ?: data?.optJSONArray("subjects")
            ?: data?.optJSONArray("list")
        ContentSafetyFilter.filterItems(parseMediaList(arr))
    }

    suspend fun getDetail(subjectId: String): MediaDetail? = withContext(Dispatchers.IO) {
        val res = client.request("GET", "/subject-api/get", params = mapOf("subjectId" to subjectId))
        val data = res.optJSONObject("data") ?: return@withContext null
        val itemObj = data.optJSONObject("subject") ?: data.optJSONObject("item") ?: data
        if (ContentSafetyFilter.isBlockedJson(itemObj)) return@withContext null

        val item = parseMediaItem(itemObj) ?: return@withContext null

        val cast = mutableListOf<CastMember>()
        val castArr = data.optJSONArray("stars") ?: data.optJSONArray("cast") ?: itemObj.optJSONArray("staffList")
        if (castArr != null) {
            for (i in 0 until castArr.length()) {
                val c = castArr.optJSONObject(i) ?: continue
                val name = c.optString("name", "").trim()
                if (name.isNotBlank()) {
                    cast.add(
                        CastMember(
                            name = name,
                            role = c.optString("character", c.optString("role", "")),
                            avatar = c.optString("avatarUrl", c.optString("avatar", ""))
                        )
                    )
                }
            }
        }

        val languages = mutableListOf<LanguageOption>()
        val dubArr = itemObj.optJSONArray("dubs") ?: data.optJSONArray("languages")
        if (dubArr != null) {
            for (i in 0 until dubArr.length()) {
                val l = dubArr.optJSONObject(i) ?: continue
                val subId = l.optString("subjectId", subjectId).ifBlank { subjectId }
                val langName = l.optString("lanName", l.optString("name", "Default")).ifBlank { "Default" }
                languages.add(
                    LanguageOption(
                        resourceId = l.optString("resourceId", "").ifBlank { null },
                        subjectId = subId,
                        name = langName,
                        type = l.optString("type", "dub")
                    )
                )
            }
        }

        // Fetch seasons & episodes via season-info
        val seasons = mutableListOf<SeasonGroup>()
        val seasonRes = client.request("GET", "/subject-api/season-info", params = mapOf("subjectId" to subjectId))
        val seasonData = seasonRes.optJSONObject("data")
        val seasonsArr = seasonData?.optJSONArray("seasons") ?: data.optJSONArray("seasons")
        if (seasonsArr != null) {
            for (i in 0 until seasonsArr.length()) {
                val s = seasonsArr.optJSONObject(i) ?: continue
                val seNum = s.optInt("se", s.optInt("seasonNumber", i + 1)).coerceAtLeast(1)
                val maxEp = s.optInt("maxEp", 0)
                val epsArr = s.optJSONArray("episodes")
                val eps = mutableListOf<EpisodeItem>()
                if (epsArr != null && epsArr.length() > 0) {
                    for (j in 0 until epsArr.length()) {
                        val e = epsArr.optJSONObject(j) ?: continue
                        val epNum = e.optInt("ep", e.optInt("episode", j + 1))
                        eps.add(
                            EpisodeItem(
                                season = seNum,
                                episode = epNum,
                                title = e.optString("title", "Episode $epNum").ifBlank { "Episode $epNum" },
                                id = e.optString("id", "${subjectId}_${seNum}_${epNum}"),
                                thumbnail = e.optString("thumbnail", "")
                            )
                        )
                    }
                } else if (maxEp > 0) {
                    for (epNum in 1..maxEp) {
                        eps.add(
                            EpisodeItem(
                                season = seNum,
                                episode = epNum,
                                title = "Episode $epNum",
                                id = "${subjectId}_${seNum}_${epNum}",
                                thumbnail = item.poster
                            )
                        )
                    }
                }
                if (eps.isNotEmpty()) seasons.add(SeasonGroup(seNum, eps))
            }
        }

        // Fetch related recommendations
        val relRes = client.request("GET", "/subject-api/related", params = mapOf("subjectId" to subjectId))
        val relData = relRes.optJSONObject("data")
        val relArr = relData?.optJSONArray("items")
            ?: relData?.optJSONArray("subjects")
            ?: data.optJSONArray("recommendations")
        val recs = ContentSafetyFilter.filterItems(parseMediaList(relArr))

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
        val playHeaders = mapOf(
            "User-Agent" to "MovieBox/4.0.02 (Android 14; Pixel 6)",
            "X-M-Version" to "4.0.02"
        )

        val paramsWithEp = LinkedHashMap<String, String>().apply {
            put("subjectId", subjectId)
            if (season > 0) put("se", season.toString())
            if (episode > 0) put("ep", episode.toString())
            if (!resourceId.isNullOrBlank()) put("resourceId", resourceId)
        }
        val paramsMovie = LinkedHashMap<String, String>().apply {
            put("subjectId", subjectId)
            if (!resourceId.isNullOrBlank()) put("resourceId", resourceId)
        }
        val paramsMovieZero = LinkedHashMap<String, String>().apply {
            put("subjectId", subjectId)
            put("se", "0")
            put("ep", "0")
            if (!resourceId.isNullOrBlank()) put("resourceId", resourceId)
        }

        // If season <= 0 or episode <= 0 (movie), try movie params first; otherwise try episode params first
        val attempts = if (season <= 0 || episode <= 0) {
            listOf(
                "/wefeed-mobile-bff/subject-api/play-info/v2" to paramsMovie,
                "/wefeed-mobile-bff/subject-api/play-info/v2" to paramsMovieZero,
                "/wefeed-mobile-bff/subject-api/play-info" to paramsMovieZero
            )
        } else {
            listOf(
                "/wefeed-mobile-bff/subject-api/play-info/v2" to paramsWithEp,
                "/wefeed-mobile-bff/subject-api/play-info/v2" to paramsMovie,
                "/wefeed-mobile-bff/subject-api/play-info/v2" to paramsMovieZero,
                "/wefeed-mobile-bff/subject-api/play-info" to paramsWithEp,
                "/wefeed-mobile-bff/subject-api/play-info" to paramsMovieZero
            )
        }

        fun maxDurationOf(arr: JSONArray?): Int {
            if (arr == null) return 0
            var m = 0
            for (i in 0 until arr.length()) {
                val dur = arr.optJSONObject(i)?.optInt("duration", 0) ?: 0
                if (dur > m) m = dur
            }
            return m
        }

        var data: JSONObject? = null
        var streamArr: JSONArray? = null
        var bestDur = -1

        for ((epPath, epParams) in attempts) {
            val res = client.request(
                method = "GET",
                endpoint = epPath,
                params = epParams,
                extraHeaders = playHeaders
            )
            val d = res.optJSONObject("data")
            val arr = d?.optJSONArray("streams") ?: d?.optJSONArray("streamList")
            if (arr != null && arr.length() > 0) {
                val dur = maxDurationOf(arr)
                if (dur > bestDur) {
                    data = d
                    streamArr = arr
                    bestDur = dur
                }
                // Full movie/episode is >= 300s (5 mins); stop immediately if we got a full stream
                if (dur >= 300) break
            } else if (data == null && d != null) {
                data = d
            }
        }

        // For movies (season <= 0) or if play-info returned short/dash streams, also fetch direct signed MP4 from resource/v2 (isVip=true)
        val hasDirectMp4 = streamArr?.let { arr -> (0 until arr.length()).any { arr.optJSONObject(it)?.optString("url", "")?.lowercase()?.contains(".mp4") == true } } ?: false
        if (bestDur < 300 || season <= 0 || !hasDirectMp4) {
            val rParams = LinkedHashMap<String, String>().apply {
                put("subjectId", subjectId)
                put("page", "1")
                put("perPage", "20")
                put("all", "0")
                put("startPosition", "1")
                put("endPosition", "1")
                put("pagerMode", "2")
                put("resolution", "0")
                put("isVip", "true")
                if (season > 0 && episode > 0) {
                    put("se", season.toString())
                    put("epFrom", episode.toString())
                    put("epTo", episode.toString())
                }
            }
            val rRes = client.request("GET", "/wefeed-mobile-bff/subject-api/resource/v2", params = rParams)
            val rData = rRes.optJSONObject("data")
            val rList = rData?.optJSONArray("list")
            if (rList != null && rList.length() > 0) {
                val converted = JSONArray()
                val totalDur = rData.optInt("durationSeconds", 0)
                for (i in 0 until rList.length()) {
                    val item = rList.optJSONObject(i) ?: continue
                    val link = item.optString("resourceLink", "").trim()
                    if (link.startsWith("http")) {
                        converted.put(
                            JSONObject().apply {
                                put("url", link)
                                put("resolutions", item.optString("resolution", "720p").ifBlank { "720p" })
                                put("duration", totalDur)
                                put("id", item.optString("id", ""))
                            }
                        )
                    }
                }
                if (converted.length() > 0) {
                    // Merge: put direct MP4 links from resource/v2 FIRST, then existing play-info streams as fallback
                    if (streamArr != null && bestDur >= 300) {
                        for (i in 0 until streamArr.length()) {
                            streamArr.optJSONObject(i)?.let { converted.put(it) }
                        }
                    }
                    streamArr = converted
                    if (data == null) data = rData
                }
            }
        }

        if (data == null) throw IllegalStateException("No stream data returned by server")

        val globalCookie = data.optString("signCookie", data.optString("cookie", ""))
        val qualities = mutableListOf<StreamQualityOption>()
        if (streamArr != null) {
            for (i in 0 until streamArr.length()) {
                val q = streamArr.optJSONObject(i) ?: continue
                val u = q.optString("url", "").trim()
                if (u.startsWith("http")) {
                    val resLabel = q.optString("resolutions", q.optString("resolution", q.optString("quality", "720p")))
                    val normalizedLabel = if (resLabel.all { it.isDigit() } && resLabel.isNotBlank()) "${resLabel}p" else resLabel.ifBlank { "720p" }
                    qualities.add(
                        StreamQualityOption(
                            url = u,
                            quality = normalizedLabel,
                            signCookie = q.optString("signCookie", globalCookie),
                            codec = q.optString("codecName", q.optString("codec", "")),
                            resourceId = q.optString("id", q.optString("resourceId", "")),
                            durationSec = q.optInt("duration", 0)
                        )
                    )
                }
            }
        }

        val chosen = qualities.firstOrNull { it.url.lowercase().contains(".mp4") && it.quality.equals(preferredQuality, ignoreCase = true) }
            ?: qualities.firstOrNull { it.url.lowercase().contains(".mp4") }
            ?: qualities.firstOrNull { it.quality.equals(preferredQuality, ignoreCase = true) }
            ?: qualities.firstOrNull()
        val primaryUrl = chosen?.url ?: data.optString("url", "").trim()
        if (!primaryUrl.startsWith("http")) {
            throw IllegalStateException("No playable stream returned by API")
        }
        if (qualities.isEmpty()) {
            qualities.add(StreamQualityOption(url = primaryUrl, quality = preferredQuality, signCookie = globalCookie))
        }

        val subtitles = mutableListOf<SubtitleTrack>()
        val subArr = data.optJSONArray("captions") ?: data.optJSONArray("subTitleList") ?: data.optJSONArray("subtitles")
        if (subArr != null) {
            for (i in 0 until subArr.length()) {
                val s = subArr.optJSONObject(i) ?: continue
                val u = s.optString("url", "").trim()
                if (u.startsWith("http")) {
                    subtitles.add(
                        SubtitleTrack(
                            url = u,
                            language = s.optString("lanName", s.optString("language", "Subtitle")).ifBlank { "Subtitle" },
                            langCode = s.optString("lan", s.optString("langCode", ""))
                        )
                    )
                }
            }
        }

        val cookie = chosen?.signCookie?.ifBlank { globalCookie } ?: globalCookie
        val referer = ""
        val userAgent = "ExoPlayerLib/2.18.7"
        val headers = LinkedHashMap<String, String>().apply {
            put("User-Agent", userAgent)
            if (cookie.isNotBlank() && !primaryUrl.contains("sign=", ignoreCase = true)) {
                val normCookie = if (cookie.contains("signCookie=") || cookie.contains("CloudFront-Policy")) cookie else "signCookie=$cookie"
                put("Cookie", normCookie)
            }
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
            durationSec = chosen?.durationSec ?: data.optInt("duration", 0),
            qualities = qualities,
            subtitles = subtitles,
            streamId = chosen?.resourceId?.ifBlank { "${subjectId}_${season}_${episode}" } ?: "${subjectId}_${season}_${episode}",
            season = season,
            episode = episode
        )
    }

    suspend fun searchSubtitles(query: String): List<SubtitleTrack> = withContext(Dispatchers.IO) {
        emptyList()
    }

    suspend fun requestOtp(account: String, type: Int = 1): AuthResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("package_name", "com.community.oneroom")
            put("type", type)
            if (account.contains("@")) {
                put("mail", account)
                put("authType", 1)
            } else {
                put("phone", account)
                put("authType", 0)
            }
        }
        val res = client.request("POST", "/wefeed-mobile-bff/user-api/get-sms-code", bodyJson = payload)
        val code = res.optInt("code", -1)
        AuthResult(success = code == 0 || code == 200, message = res.optString("msg", "OTP Sent"))
    }

    suspend fun login(account: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("password", StreamApiClient.md5Hex(password))
            put("package_name", "com.community.oneroom")
            put("type", 0)
            if (account.contains("@")) {
                put("mail", account)
                put("authType", 1)
            } else {
                put("phone", account)
                put("authType", 0)
            }
        }
        val res = client.request("POST", "/wefeed-mobile-bff/user-api/login", bodyJson = payload)
        val data = res.optJSONObject("data")
        val token = data?.optString("token", "").orEmpty()
        val uid = data?.optString("userId", "").orEmpty()
        val code = res.optInt("code", -1)
        if ((code == 0 || code == 200) && token.isNotBlank()) {
            config.updateSession(token = token, uid = uid, guest = false, name = account)
            AuthResult(success = true, message = "Logged in", token = token, userId = uid)
        } else {
            AuthResult(success = false, message = res.optString("msg", "Login failed"))
        }
    }

    suspend fun register(account: String, password: String, otp: String): AuthResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("password", StreamApiClient.md5Hex(password))
            put("verificationCode", otp)
            put("package_name", "com.community.oneroom")
            put("type", 1)
            if (account.contains("@")) {
                put("mail", account)
                put("authType", 1)
            } else {
                put("phone", account)
                put("authType", 0)
            }
        }
        val res = client.request("POST", "/wefeed-mobile-bff/user-api/register", bodyJson = payload)
        val data = res.optJSONObject("data")
        val token = data?.optString("token", "").orEmpty()
        val uid = data?.optString("userId", "").orEmpty()
        val code = res.optInt("code", -1)
        if ((code == 0 || code == 200) && token.isNotBlank()) {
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
            val target = obj.optJSONObject("subject") ?: obj
            if (ContentSafetyFilter.isBlockedJson(target)) continue
            parseMediaItem(target)?.let { out.add(it) }
        }
        return out
    }

    private fun parseMediaItem(obj: JSONObject): MediaItem? {
        val id = obj.optString("subjectId", obj.optString("id", "")).trim()
        val title = obj.optString("title", obj.optString("name", "")).trim()
        if (id.isBlank() || title.isBlank()) return null

        val coverObj = obj.optJSONObject("cover")
        val poster = coverObj?.optString("url", "").orEmpty()
            .ifBlank { obj.optString("cover", "") }
            .ifBlank { obj.optString("poster", "") }
            .ifBlank { obj.optString("image", "") }

        val score = obj.optString("imdbRatingValue", obj.optString("score", "N/A")).ifBlank { "N/A" }
        val releaseDate = obj.optString("releaseDate", obj.optString("releaseYear", obj.optString("year", "")))
        val year = if (releaseDate.length >= 4) releaseDate.take(4) else releaseDate.ifBlank { "N/A" }
        val durationSec = obj.optInt("duration", 0)
        val runtime = obj.optString("runtime", "").ifBlank {
            if (durationSec > 60) "${durationSec / 60}m" else ""
        }

        return MediaItem(
            subjectId = id,
            title = title,
            poster = poster,
            score = score,
            releaseYear = year,
            subjectType = obj.optInt("subjectType", 1),
            runtime = runtime,
            description = obj.optString("description", obj.optString("intro", "")),
            actionType = obj.optString("actionType", if (obj.optInt("subjectType", 1) == 2) "tv" else "movie"),
            categoryId = obj.optString("genre", obj.optString("categoryId", "")).ifBlank { null },
            isFavorite = db.isInWatchlist(id)
        )
    }
}
