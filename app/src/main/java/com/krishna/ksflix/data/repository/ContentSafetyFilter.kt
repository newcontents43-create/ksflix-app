package com.krishna.ksflix.data.repository

import com.krishna.ksflix.data.model.HomeSection
import com.krishna.ksflix.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject

object ContentSafetyFilter {

    private val BLOCKED_TYPE_TOKENS = listOf(
        "short", "reel", "music", "song", "audio", "live", "sport",
        "game", "novel", "book", "comic", "manga", "podcast", "radio",
        "news", "education", "promo", "banner_ad", "h5", "webview",
        "external", "minidrama", "mini_drama", "short_tv", "shorttv",
        "short_drama", "vertical", "adult", "nsfw", "erotic", "hentai", "xxx"
    )

    private val ADULT_RATING_REGEX = Regex(
        """(\bnc[\s-]?17\b|\br[\s-]?18\b|\b18\+\b|\b21\+\b|\bxxx\b|\badult\b|\bx[\s-]?rated\b|\ba[\s-]?rated\b|\bnsfw\b|^x$|^nc17$)""",
        RegexOption.IGNORE_CASE
    )

    private val ADULT_GENRE_REGEX = Regex(
        """(\badult\b|\berotic(a)?\b|\bhentai\b|\becchi\b|\bsoftcore\b|\bhardcore\b|\bporn(o|ography)?\b|\bnsfw\b|\bxxx\b|\bnud(e|es|ity)\b|\bsex(y|ual)?\b|\bb[\s-]?grade\b|\bsmut\b|\bgravure\b|\bjav\b|\buncut\b|\byaoi\b|\byuri\b|\bdoujin(shi)?\b|\bmusic\b|\bshort(s|[\s-]?tv|[\s-]?drama)?\b|\breels?\b|\blive\b|\bsports?\b|\bpodcast\b|\baudiobook\b|\bnovel\b|\bnews\b|\bgame(s|ing)?\b)""",
        RegexOption.IGNORE_CASE
    )

    private val ADULT_STRICT_REGEX = Regex(
        """(\b18\+\b|\b21\+\b|\b18\s*plus\b|\bnc[\s-]?17\b|\br[\s-]?18\b|\bxxx\b|\bporn(o|hub|ography)?\b|\bhentai\b|\berotic(a)?\b|\bnsfw\b|\bsoftcore\b|\bhardcore\b|\bnude(s|ity)?\b|\bstrip(per|tease)\b|\bmilf\b|\bbrazzers\b|\bplayboy\b|\bjav\b|\bgravure\b|\bonlyfans\b|\bcamgirl\b|\bsex(y|tape|ual)?\b|\bkamasutra\b|\bmastram\b|\bcharmsukh\b|\bgandii?\s*baat\b|\bpalang\s*tod\b|\bkavita\s*bhabhi\b|\bsuhagraat\b|\bchudai\b|\bdesisex\b|\bb[\s-]?grade\b|\bullu\b|\balt\s*balaji\b|\bkooku\b|\bnuefliks\b|\bprimeshots?\b|\bprimeplay\b|\bvoovi\b|\bmoodx\b|\bhitprime\b|\bbesharams?\b|\bfliz\s*movies?\b|\bhotshots?\b|\bhotx\b|\bhotmasti\b|\bneonx\b|\bchikooflix\b|\bbigshots?\b|\byessma\b|\bkangan\b|\brabbit\s*(movies?|originals?|app)\b|\bhunterr?\s*ott\b|\bwow\s*originals?\b|\bboom\s*movies?\b)""",
        RegexOption.IGNORE_CASE
    )

    private val ADULT_TITLE_EXTRA_REGEX = Regex(
        """(\buncut\b|\badult\b|\becchi\b|\byaoi\b|\byuri\b|\bsteamy\b|\bsensual\b|\bseduction\b|\bhot\s+(web\s*series|movies?|clips?|videos?|scenes?|romance|bhabhi|aunty|girl)\b|\bbold\s+(web\s*series|movies?|scenes?|hindi)\b|\bbhabhi\b|\bsexy\b|\bunrated\b)""",
        RegexOption.IGNORE_CASE
    )

    private val NON_VIDEO_SECTION_REGEX = Regex(
        """(\bshort\s*(tv|drama|video|film|clip)s?\b|\bshorts\b|\bmini\s*dramas?\b|\breels?\b|\bmusic\b|\bsongs?\b|\blive\s*(tv|sports?|match|stream)s?\b|\bsports?\b|\bcricket\b|\bfootball\b|\bpodcasts?\b|\baudiobooks?\b|\bnovels?\b|\bgames?\b|\bnews\b|\beducation\b|\blate\s*night\b|\bhot\b|\bbold\b)""",
        RegexOption.IGNORE_CASE
    )

    private val NON_VIDEO_TITLE_REGEX = Regex(
        """(\bfull\s+song\b|\bofficial\s+(music\s+video|audio|lyric(al)?\s+video)\b|\blyrical\s+video\b|\blive\s+(match|stream|cricket|football)\b|\bmatch\s+highlights\b|\bshort\s*tv\b|\breels?\s+compilation\b)""",
        RegexOption.IGNORE_CASE
    )

    private fun isBlockedTypeString(raw: String?): Boolean {
        val v = raw?.trim()?.lowercase().orEmpty()
        if (v.isEmpty()) return false
        return BLOCKED_TYPE_TOKENS.any { v.contains(it) }
    }

    private fun extractStringOrArray(obj: JSONObject, vararg keys: String): String {
        val sb = StringBuilder()
        for (k in keys) {
            if (!obj.has(k) || obj.isNull(k)) continue
            when (val v = obj.opt(k)) {
                is String -> sb.append(' ').append(v)
                is JSONArray -> {
                    for (i in 0 until v.length()) {
                        val el = v.opt(i)
                        if (el is String) sb.append(' ').append(el)
                        else if (el is JSONObject) {
                            sb.append(' ').append(el.optString("name", ""))
                            sb.append(' ').append(el.optString("title", ""))
                            sb.append(' ').append(el.optString("tagName", ""))
                        }
                    }
                }
            }
        }
        return sb.toString().trim()
    }

    private fun matchesAdultText(text: String?, isTitle: Boolean): Boolean {
        val t = text?.trim().orEmpty()
        if (t.isEmpty()) return false
        if (ADULT_STRICT_REGEX.containsMatchIn(t)) return true
        if (isTitle && ADULT_TITLE_EXTRA_REGEX.containsMatchIn(t)) return true
        return false
    }

    fun isBlockedJson(src: JSONObject): Boolean {
        val boolFlags = arrayOf("isAdult", "adult", "isNsfw", "nsfw", "is18Plus", "isR18", "erotic")
        for (f in boolFlags) {
            if (src.optBoolean(f, false)) return true
            if (src.optInt(f, 0) == 1) return true
            val sv = src.optString(f, "").trim().lowercase()
            if (sv == "true" || sv == "1" || sv == "yes") return true
        }

        // Strict category whitelist: only 1 (Movie) and 2 (Web Series / Anime)
        val rawType = src.optString("subjectType", src.optString("type", "")).trim()
        val stInt = rawType.toIntOrNull()
        if (stInt != null && stInt != 0 && stInt != 1 && stInt != 2) return true
        if (stInt == null && isBlockedTypeString(rawType)) return true

        val metaTypes = extractStringOrArray(
            src, "actionType", "mediaType", "contentType", "resourceType",
            "categoryName", "channelName", "corner", "badge", "cornerMark", "tabName"
        )
        if (isBlockedTypeString(metaTypes) || matchesAdultText(metaTypes, isTitle = true)) return true

        val ratingText = extractStringOrArray(
            src, "rating", "ageRating", "classification", "certificate",
            "mpaa", "restrictLevel", "contentRating", "parentalRating"
        )
        if (ratingText.isNotEmpty() && ADULT_RATING_REGEX.containsMatchIn(ratingText)) return true

        val genreText = extractStringOrArray(
            src, "genre", "genres", "tags", "tagList", "labels", "categories", "subjectTags"
        )
        if (genreText.isNotEmpty() && ADULT_GENRE_REGEX.containsMatchIn(genreText)) return true

        val titleText = extractStringOrArray(src, "title", "name", "subjectTitle", "subTitle")
        if (matchesAdultText(titleText, isTitle = true)) return true
        if (NON_VIDEO_TITLE_REGEX.containsMatchIn(titleText)) return true

        val descText = extractStringOrArray(src, "description", "desc", "introduction")
        if (matchesAdultText(descText, isTitle = false)) return true

        return false
    }

    fun isBlockedItem(item: MediaItem): Boolean {
        if (item.subjectType != 1 && item.subjectType != 2) return true
        if (isBlockedTypeString(item.actionType)) return true
        if (matchesAdultText(item.title, isTitle = true)) return true
        if (matchesAdultText(item.description, isTitle = false)) return true
        if (NON_VIDEO_TITLE_REGEX.containsMatchIn(item.title)) return true
        return false
    }

    fun isBlockedSection(section: HomeSection): Boolean {
        if (isBlockedTypeString(section.type)) return true
        if (matchesAdultText(section.title, isTitle = true)) return true
        if (NON_VIDEO_SECTION_REGEX.containsMatchIn(section.title)) return true
        return false
    }

    fun filterItems(items: List<MediaItem>): List<MediaItem> {
        return items.filterNot { isBlockedItem(it) }
    }

    fun filterSections(sections: List<HomeSection>): List<HomeSection> {
        return sections.mapNotNull { sec ->
            if (isBlockedSection(sec)) return@mapNotNull null
            val clean = filterItems(sec.items)
            if (clean.isEmpty()) null else sec.copy(items = clean)
        }
    }

    fun isBlockedQuery(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return false
        return matchesAdultText(q, isTitle = true) ||
            NON_VIDEO_SECTION_REGEX.containsMatchIn(q) ||
            NON_VIDEO_TITLE_REGEX.containsMatchIn(q)
    }

    fun isBlockedSuggestion(suggestion: String): Boolean = isBlockedQuery(suggestion)
}
