package com.bmtube.app.data

import android.content.Context

/**
 * Stockage local sur le téléphone (aucun compte requis).
 */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("bm_tube_prefs", Context.MODE_PRIVATE)

    fun isAudioOnly(): Boolean = prefs.getBoolean("audio_only", false)
    fun setAudioOnly(value: Boolean) = prefs.edit().putBoolean("audio_only", value).apply()

    fun isBackgroundPlayEnabled(): Boolean = prefs.getBoolean("bg_play", true)
    fun setBackgroundPlayEnabled(value: Boolean) = prefs.edit().putBoolean("bg_play", value).apply()

    fun getSubscriptions(): Set<String> =
        prefs.getStringSet("subs", emptySet())?.toSet() ?: emptySet()

    fun toggleSubscription(channel: String): Set<String> {
        val updated = getSubscriptions().toMutableSet()
        if (!updated.add(channel)) updated.remove(channel)
        prefs.edit().putStringSet("subs", updated).apply()
        return updated
    }

    fun getLikes(): Set<String> =
        prefs.getStringSet("likes", emptySet())?.toSet() ?: emptySet()

    fun toggleLike(videoId: String): Set<String> {
        val updated = getLikes().toMutableSet()
        if (!updated.add(videoId)) updated.remove(videoId)
        prefs.edit().putStringSet("likes", updated).apply()
        return updated
    }
}
