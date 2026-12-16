package com.krishna.ksflix.di

import android.content.Context
import com.krishna.ksflix.data.config.ApiConfigManager
import com.krishna.ksflix.data.local.CatalogCache
import com.krishna.ksflix.data.local.LocalDatabaseHelper
import com.krishna.ksflix.data.remote.StreamApiClient
import com.krishna.ksflix.data.repository.MediaRepository
import com.krishna.ksflix.download.DownloadManagerHelper
import com.krishna.ksflix.updater.AppUpdater

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val configManager = ApiConfigManager(appContext)
    val databaseHelper = LocalDatabaseHelper(appContext)
    val catalogCache = CatalogCache()
    val apiClient = StreamApiClient(configManager)
    val repository = MediaRepository(apiClient, databaseHelper, configManager)
    val downloadManager = DownloadManagerHelper(appContext, databaseHelper)
    val appUpdater = AppUpdater(appContext, apiClient.okHttpClient, configManager)
}
