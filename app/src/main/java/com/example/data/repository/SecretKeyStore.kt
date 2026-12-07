package com.example.data.repository

import android.content.Context

class SecretKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun saveApiKey(apiKey: String) {
        prefs.edit().putString(KEY_VIDEO_API, apiKey.trim()).apply()
    }

    fun getApiKey(): String = prefs.getString(KEY_VIDEO_API, "").orEmpty()

    fun hasApiKey(): Boolean = getApiKey().isNotBlank()

    fun clearApiKey() {
        prefs.edit().remove(KEY_VIDEO_API).apply()
    }

    fun getMaskedApiKey(): String {
        val raw = getApiKey()
        if (raw.isBlank()) return "Not configured"
        if (raw.length <= 8) return "••••••••"
        return "${raw.take(4)}••••••••${raw.takeLast(4)}"
    }

    private companion object {
        const val PREFS_NAME = "motion_ai_studio_secure_prefs"
        const val KEY_VIDEO_API = "video_provider_api_key"
    }
}
