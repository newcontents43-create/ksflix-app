package com.krishna.ksflix.data.local

import com.krishna.ksflix.data.model.HomeSection
import com.krishna.ksflix.data.model.MediaDetail
import java.util.concurrent.ConcurrentHashMap

class CatalogCache {

    private data class Entry<T>(val data: T, val savedAtMs: Long)

    companion object {
        private const val TTL_MS = 5 * 60 * 1000L
    }

    private val tabCache = ConcurrentHashMap<Int, Entry<List<HomeSection>>>()
    private val detailCache = ConcurrentHashMap<String, Entry<MediaDetail>>()
    private val sectionCache = ConcurrentHashMap<String, HomeSection>()

    fun getTab(tabId: Int): List<HomeSection>? {
        val e = tabCache[tabId] ?: return null
        return if (System.currentTimeMillis() - e.savedAtMs <= TTL_MS) e.data else null
    }

    fun putTab(tabId: Int, sections: List<HomeSection>) {
        if (sections.isNotEmpty()) {
            tabCache[tabId] = Entry(sections, System.currentTimeMillis())
        }
    }

    fun getDetail(subjectId: String): MediaDetail? {
        val e = detailCache[subjectId] ?: return null
        return if (System.currentTimeMillis() - e.savedAtMs <= TTL_MS) e.data else null
    }

    fun putDetail(subjectId: String, detail: MediaDetail) {
        detailCache[subjectId] = Entry(detail, System.currentTimeMillis())
    }

    fun putSection(key: String, section: HomeSection) {
        sectionCache[key] = section
    }

    fun getSection(key: String): HomeSection? = sectionCache[key]

    fun clear() {
        tabCache.clear()
        detailCache.clear()
        sectionCache.clear()
    }
}
