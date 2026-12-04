package com.scriptable.android.data

import android.content.Context
import org.json.JSONObject

data class WidgetConfig(
    val scriptId: String,
    val parameter: String
)

object WidgetStore {
    private const val PREFS = "widgets"
    private const val PREFIX_CONFIG = "config_"
    private const val PREFIX_URL = "url_"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(context: Context, appWidgetId: Int): WidgetConfig? {
        val raw = prefs(context).getString(PREFIX_CONFIG + appWidgetId, null) ?: return null
        return try {
            val json = JSONObject(raw)
            WidgetConfig(
                scriptId = json.optString("scriptId"),
                parameter = json.optString("parameter", "")
            )
        } catch (e: Throwable) {
            null
        }
    }

    fun put(context: Context, appWidgetId: Int, config: WidgetConfig) {
        val json = JSONObject()
            .put("scriptId", config.scriptId)
            .put("parameter", config.parameter)
        prefs(context).edit().putString(PREFIX_CONFIG + appWidgetId, json.toString()).apply()
    }

    fun remove(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove(PREFIX_CONFIG + appWidgetId)
            .remove(PREFIX_URL + appWidgetId)
            .apply()
    }

    fun lastUrl(context: Context, appWidgetId: Int): String? =
        prefs(context).getString(PREFIX_URL + appWidgetId, null)

    fun setLastUrl(context: Context, appWidgetId: Int, url: String?) {
        val editor = prefs(context).edit()
        if (url.isNullOrBlank()) editor.remove(PREFIX_URL + appWidgetId)
        else editor.putString(PREFIX_URL + appWidgetId, url)
        editor.apply()
    }
}
