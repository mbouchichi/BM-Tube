package com.bmtube.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Stockage local privé sur le téléphone (aucun compte requis).
 */
class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("bm_tube_v3_prefs", Context.MODE_PRIVATE)

    fun isAudioOnly(): Boolean = prefs.getBoolean("audio_only", false)
    fun setAudioOnly(v: Boolean) = prefs.edit().putBoolean("audio_only", v).apply()

    fun isBackgroundPlayEnabled(): Boolean = prefs.getBoolean("bg_play", true)
    fun setBackgroundPlayEnabled(v: Boolean) = prefs.edit().putBoolean("bg_play", v).apply()

    fun isWifiOnlyDownload(): Boolean = prefs.getBoolean("wifi_only_dl", false)
    fun setWifiOnlyDownload(v: Boolean) = prefs.edit().putBoolean("wifi_only_dl", v).apply()

    fun isAmoledMode(): Boolean = prefs.getBoolean("amoled_mode", true)
    fun setAmoledMode(v: Boolean) = prefs.edit().putBoolean("amoled_mode", v).apply()

    fun getAccentKey(): String = prefs.getString("accent_key", "red") ?: "red"
    fun setAccentKey(key: String) = prefs.edit().putString("accent_key", key).apply()

    fun getLastSearch(): String = prefs.getString("last_search", "") ?: ""
    fun setLastSearch(q: String) {
        if (q.isNotBlank()) prefs.edit().putString("last_search", q.trim()).apply()
    }

    fun getLikes(): Set<String> = prefs.getStringSet("likes", emptySet())?.toSet() ?: emptySet()
    fun toggleLike(videoId: String): Set<String> {
        val updated = getLikes().toMutableSet()
        if (!updated.add(videoId)) updated.remove(videoId)
        prefs.edit().putStringSet("likes", updated).apply()
        return updated
    }

    // ---------- Abonnements locaux ----------
    fun getSubscriptions(): List<ChannelSubscription> {
        val raw = prefs.getString("subs_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val name = o.optString("name")
                    if (name.isNotBlank()) add(ChannelSubscription(name, o.optString("url")))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun toggleSubscription(name: String, url: String): List<ChannelSubscription> {
        val list = getSubscriptions().toMutableList()
        val idx = list.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (idx >= 0) list.removeAt(idx) else list.add(0, ChannelSubscription(name, url))
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("url", it.url)) }
        prefs.edit().putString("subs_json", arr.toString()).apply()
        return list
    }

    // ---------- Reprise automatique ("Reprendre la lecture") ----------
    fun getResumeEntries(): List<ResumeEntry> {
        val raw = prefs.getString("resume_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ResumeEntry(
                            video = o.getJSONObject("video").toVideoItem(),
                            positionMs = o.optLong("pos", 0L),
                            updatedAt = o.optLong("ts", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun saveResumePosition(video: VideoItem, positionMs: Long) {
        if (video.isOffline || positionMs < 10_000L) return
        val list = getResumeEntries().toMutableList()
        list.removeAll { it.video.id == video.id }
        list.add(0, ResumeEntry(video, positionMs, System.currentTimeMillis()))
        val trimmed = list.take(12)
        val arr = JSONArray()
        trimmed.forEach { entry ->
            arr.put(JSONObject().apply {
                put("video", entry.video.toJson())
                put("pos", entry.positionMs)
                put("ts", entry.updatedAt)
            })
        }
        prefs.edit().putString("resume_json", arr.toString()).apply()
    }

    fun removeResume(videoId: String): List<ResumeEntry> {
        val list = getResumeEntries().filterNot { it.video.id == videoId }
        val arr = JSONArray()
        list.forEach { entry ->
            arr.put(JSONObject().apply {
                put("video", entry.video.toJson())
                put("pos", entry.positionMs)
                put("ts", entry.updatedAt)
            })
        }
        prefs.edit().putString("resume_json", arr.toString()).apply()
        return list
    }

    // ---------- Playlists locales ----------
    fun getPlaylists(): List<LocalPlaylist> {
        val raw = prefs.getString("playlists_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val itemsArr = o.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            add(itemsArr.getJSONObject(j).toVideoItem())
                        }
                    }
                    add(LocalPlaylist(o.getString("id"), o.getString("name"), items))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun savePlaylists(list: List<LocalPlaylist>) {
        val arr = JSONArray()
        list.forEach { pl ->
            val itemsArr = JSONArray()
            pl.items.forEach { itemsArr.put(it.toJson()) }
            arr.put(JSONObject().apply {
                put("id", pl.id)
                put("name", pl.name)
                put("items", itemsArr)
            })
        }
        prefs.edit().putString("playlists_json", arr.toString()).apply()
    }

    fun createPlaylist(name: String): List<LocalPlaylist> {
        val clean = name.trim()
        if (clean.isEmpty()) return getPlaylists()
        val list = getPlaylists().toMutableList()
        list.add(0, LocalPlaylist(UUID.randomUUID().toString(), clean, emptyList()))
        savePlaylists(list)
        return list
    }

    fun deletePlaylist(playlistId: String): List<LocalPlaylist> {
        val list = getPlaylists().filterNot { it.id == playlistId }
        savePlaylists(list)
        return list
    }

    fun addVideoToPlaylist(playlistId: String, video: VideoItem): List<LocalPlaylist> {
        val list = getPlaylists().map { pl ->
            if (pl.id == playlistId && pl.items.none { it.id == video.id }) {
                pl.copy(items = listOf(video) + pl.items)
            } else pl
        }
        savePlaylists(list)
        return list
    }

    fun removeVideoFromPlaylist(playlistId: String, videoId: String): List<LocalPlaylist> {
        val list = getPlaylists().map { pl ->
            if (pl.id == playlistId) pl.copy(items = pl.items.filterNot { it.id == videoId })
            else pl
        }
        savePlaylists(list)
        return list
    }

    // ---------- Sauvegarde / Export / Import JSON ----------
    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("version", 3)
        root.put("subs", JSONArray(prefs.getString("subs_json", "[]")))
        root.put("playlists", JSONArray(prefs.getString("playlists_json", "[]")))
        root.put("likes", JSONArray(getLikes().toList()))
        return root.toString()
    }

    fun importBackupJson(raw: String): Result<Unit> = runCatching {
        val root = JSONObject(raw)
        root.optJSONArray("subs")?.let {
            prefs.edit().putString("subs_json", it.toString()).apply()
        }
        root.optJSONArray("playlists")?.let {
            prefs.edit().putString("playlists_json", it.toString()).apply()
        }
        root.optJSONArray("likes")?.let { arr ->
            val s = mutableSetOf<String>()
            for (i in 0 until arr.length()) s.add(arr.getString(i))
            prefs.edit().putStringSet("likes", s).apply()
        }
    }

    fun clearHistory() {
        prefs.edit().remove("last_search").remove("resume_json").apply()
    }

    private fun VideoItem.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("channelName", channelName)
        put("channelUrl", channelUrl)
        put("viewsText", viewsText)
        put("durationSec", durationSec)
        put("url", url)
        put("thumbnailUrl", thumbnailUrl)
    }

    private fun JSONObject.toVideoItem(): VideoItem = VideoItem(
        id = optString("id"),
        title = optString("title"),
        channelName = optString("channelName"),
        channelUrl = optString("channelUrl"),
        viewsText = optString("viewsText"),
        durationSec = optLong("durationSec", 0L),
        url = optString("url"),
        thumbnailUrl = optString("thumbnailUrl")
    )
}
