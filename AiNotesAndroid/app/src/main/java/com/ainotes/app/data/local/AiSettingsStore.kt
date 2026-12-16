package com.ainotes.app.data.local

import android.content.Context
import android.content.SharedPreferences

data class AiConfig(
    val baseUrl: String = DEFAULT_BASE_URL,
    val apiKey: String = "",
    val model: String = DEFAULT_MODEL
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_MODEL = "gpt-4o-mini"
    }
}

class AiSettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("ai_notes_prefs", Context.MODE_PRIVATE)

    fun loadConfig(): AiConfig {
        return AiConfig(
            baseUrl = prefs.getString(KEY_BASE_URL, AiConfig.DEFAULT_BASE_URL)
                ?.trim()
                ?.ifBlank { AiConfig.DEFAULT_BASE_URL }
                ?: AiConfig.DEFAULT_BASE_URL,
            apiKey = prefs.getString(KEY_API_KEY, "")?.trim().orEmpty(),
            model = prefs.getString(KEY_MODEL, AiConfig.DEFAULT_MODEL)
                ?.trim()
                ?.ifBlank { AiConfig.DEFAULT_MODEL }
                ?: AiConfig.DEFAULT_MODEL
        )
    }

    fun saveConfig(config: AiConfig) {
        prefs.edit()
            .putString(KEY_BASE_URL, config.baseUrl.trim().trimEnd('/'))
            .putString(KEY_API_KEY, config.apiKey.trim())
            .putString(KEY_MODEL, config.model.trim())
            .apply()
    }

    private companion object {
        const val KEY_BASE_URL = "ai_base_url"
        const val KEY_API_KEY = "ai_api_key"
        const val KEY_MODEL = "ai_model"
    }
}
