package com.krishna.ksflix.download

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

@OptIn(UnstableApi::class)
object Media3OfflineCache {
    const val DASH_PREFIX = "media3_dash::"

    @Volatile
    private var cache: SimpleCache? = null

    fun isMedia3DashPath(path: String?): Boolean =
        !path.isNullOrBlank() && path.startsWith(DASH_PREFIX)

    fun extractDashUrl(path: String): String =
        path.removePrefix(DASH_PREFIX)

    fun getCache(context: Context): SimpleCache {
        return cache ?: synchronized(this) {
            cache ?: run {
                val appCtx = context.applicationContext
                val dir = File(appCtx.getExternalFilesDir(null) ?: appCtx.filesDir, "media3_dash_cache")
                if (!dir.exists()) dir.mkdirs()
                SimpleCache(dir, NoOpCacheEvictor(), StandaloneDatabaseProvider(appCtx)).also {
                    cache = it
                }
            }
        }
    }
}
