package com.sia.assistant

import android.content.Context

/** Stores the user's own API settings on this phone only. No key is ever baked into the app. */
object Prefs {
    private const val FILE = "sia_prefs"
    private const val KEY_API_KEY = "api_key"
    private const val KEY_BASE_URL = "base_url"
    private const val KEY_MODEL = "model"

    const val DEFAULT_BASE_URL = "https://coarena.ai/api/v1"
    val MODELS = listOf("deepseek-v4-1-flash-1017", "gpt-6-luna")

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun apiKey(ctx: Context): String = prefs(ctx).getString(KEY_API_KEY, "") ?: ""

    fun baseUrl(ctx: Context): String =
        prefs(ctx).getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL

    fun model(ctx: Context): String =
        prefs(ctx).getString(KEY_MODEL, MODELS[0]) ?: MODELS[0]

    fun save(ctx: Context, apiKey: String, baseUrl: String, model: String) {
        prefs(ctx).edit()
            .putString(KEY_API_KEY, apiKey.trim())
            .putString(KEY_BASE_URL, baseUrl.trim().ifEmpty { DEFAULT_BASE_URL })
            .putString(KEY_MODEL, model.trim().ifEmpty { MODELS[0] })
            .apply()
    }
}
