package com.krishna.ksflix.data.config

import android.content.Context
import android.content.SharedPreferences

class ApiConfigManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ksflix_prefs", Context.MODE_PRIVATE)

    companion object {
        const val DEFAULT_GUEST_TOKEN =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJ1aWQiOjcwNjU5NDg0MTAyMTM4MTYyMzIsInV0cCI6MSwiZXhwIjoxNzkxNzMyMjMzLCJpYXQiOjE3ODM5NTU5MzN9.7iyEzTj4vWAbOF0oXwNnZ0p3Nc1QaO6K9eMiGFyVfGs"
        const val DEFAULT_GUEST_UID = "7065948410213816232"
        const val DEFAULT_UPDATE_MANIFEST_URL = ""

        val DEFAULT_HOST_POOL = listOf(
            "https://apig.inmoviebox.com",
            "https://api6.aoneroom.com",
            "https://api5.aoneroom.com",
            "https://api4.aoneroom.com",
            "https://api4sg.aoneroom.com",
            "https://api3.aoneroom.com",
            "https://api6sg.aoneroom.com",
            "https://api.inmoviebox.com"
        )

        private const val KEY_CUSTOM_BASE_URL = "custom_base_url"
        private const val KEY_UPDATE_MANIFEST_URL = "update_manifest_url"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_IS_GUEST = "is_guest"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_DEFAULT_QUALITY = "default_quality"
        private const val KEY_SUBTITLE_SIZE = "subtitle_size"
        private const val KEY_DISMISSED_NOTICE = "dismissed_notice_id"
        private const val KEY_WEATHER_MODE = "weather_mode"
    }

    var customBaseUrl: String
        get() = prefs.getString(KEY_CUSTOM_BASE_URL, "")?.trim().orEmpty()
        set(value) = prefs.edit().putString(KEY_CUSTOM_BASE_URL, value.trim().trimEnd('/')).apply()

    var updateManifestUrl: String
        get() = prefs.getString(KEY_UPDATE_MANIFEST_URL, DEFAULT_UPDATE_MANIFEST_URL)
            ?.trim().orEmpty().ifBlank { DEFAULT_UPDATE_MANIFEST_URL }
        set(value) = prefs.edit().putString(KEY_UPDATE_MANIFEST_URL, value.trim()).apply()

    var authToken: String
        get() = prefs.getString(KEY_AUTH_TOKEN, DEFAULT_GUEST_TOKEN).orEmpty().ifBlank { DEFAULT_GUEST_TOKEN }
        set(value) = prefs.edit().putString(KEY_AUTH_TOKEN, value).apply()

    var userId: String
        get() = prefs.getString(KEY_USER_ID, DEFAULT_GUEST_UID).orEmpty().ifBlank { DEFAULT_GUEST_UID }
        set(value) = prefs.edit().putString(KEY_USER_ID, value).apply()

    var isGuestMode: Boolean
        get() = prefs.getBoolean(KEY_IS_GUEST, true)
        set(value) = prefs.edit().putBoolean(KEY_IS_GUEST, value).apply()

    var userName: String
        get() = prefs.getString(KEY_USER_NAME, "Guest").orEmpty()
        set(value) = prefs.edit().putString(KEY_USER_NAME, value).apply()

    var defaultQuality: String
        get() = prefs.getString(KEY_DEFAULT_QUALITY, "720p").orEmpty()
        set(value) = prefs.edit().putString(KEY_DEFAULT_QUALITY, value).apply()

    var subtitleFontSizeSp: Float
        get() = prefs.getFloat(KEY_SUBTITLE_SIZE, 18f)
        set(value) = prefs.edit().putFloat(KEY_SUBTITLE_SIZE, value.coerceIn(12f, 32f)).apply()

    var weatherMode: Int
        get() = prefs.getInt(KEY_WEATHER_MODE, 0)
        set(value) = prefs.edit().putInt(KEY_WEATHER_MODE, value).apply()

    var dismissedNoticeId: String
        get() = prefs.getString(KEY_DISMISSED_NOTICE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_DISMISSED_NOTICE, value).apply()

    fun getHostPool(): List<String> {
        val custom = customBaseUrl
        return if (custom.startsWith("http://") || custom.startsWith("https://")) {
            listOf(custom) + DEFAULT_HOST_POOL.filterNot { it.equals(custom, ignoreCase = true) }
        } else {
            DEFAULT_HOST_POOL
        }
    }

    fun updateSession(token: String, uid: String? = null, guest: Boolean? = null, name: String? = null) {
        val ed = prefs.edit().putString(KEY_AUTH_TOKEN, token)
        if (!uid.isNullOrBlank()) ed.putString(KEY_USER_ID, uid)
        if (guest != null) ed.putBoolean(KEY_IS_GUEST, guest)
        if (!name.isNullOrBlank()) ed.putString(KEY_USER_NAME, name)
        ed.apply()
    }

    fun resetToGuest() {
        prefs.edit()
            .putString(KEY_AUTH_TOKEN, DEFAULT_GUEST_TOKEN)
            .putString(KEY_USER_ID, DEFAULT_GUEST_UID)
            .putBoolean(KEY_IS_GUEST, true)
            .putString(KEY_USER_NAME, "Guest")
            .apply()
    }
}
