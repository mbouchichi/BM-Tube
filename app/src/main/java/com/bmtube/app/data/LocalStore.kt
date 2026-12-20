package com.bmtube.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stockage local sur le téléphone (aucun compte requis).
 */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("bm_tube_v2_prefs", Context.MODE_PRIVATE)

    fun isAudioOnly(): Boolean = prefs.getBoolean("audio_only", false)
    fun setAudioOnly(value: Boolean) = prefs.edit().putBoolean("audio_only", value).apply()

    fun isBackgroundPlayEnabled(): Boolean = prefs.getBoolean("bg_play", true)
    fun setBackgroundPlayEnabled(value: Boolean) = prefs.edit().putBoolean("bg_play", value).apply()

    fun getLastSearch(): String = prefs.getString("last_search", "") ?: ""
    fun setLastSearch(query: String) {
        if (query.isNotBlank()) prefs.edit().putString("last_search", query.trim()).apply()
    }

    fun getLikes(): Set<String> =
        prefs.getStringSet("likes", emptySet())?.toSet() ?: emptySet()

    fun toggleLike(videoId: String): Set<String> {
        val updated = getLikes().toMutableSet()
        if (!updated.add(videoId)) updated.remove(videoId)
        prefs.edit().putStringSet("likes", updated).apply()
        return updated
    }

    fun getSubscriptions(): List<ChannelSubscription> {
        val raw = prefs.getString("subs_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name")
                    val url = obj.optString("url")
                    if (name.isNotBlank()) add(ChannelSubscription(name, url))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun toggleSubscription(name: String, url: String): List<ChannelSubscription> {
        val list = getSubscriptions().toMutableList()
        val existing = list.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (existing >= 0) {
            list.removeAt(existing)
        } else {
            list.add(0, ChannelSubscription(name = name, url = url))
        }
        val arr = JSONArray()
        list.forEach { sub ->
            arr.put(JSONObject().apply {
                put("name", sub.name)
                put("url", sub.url)
            })
        }
        prefs.edit().putString("subs_json", arr.toString()).apply()
        return list
    }

    fun clearHistory() {
        prefs.edit().remove("last_search").apply()
    }
}
