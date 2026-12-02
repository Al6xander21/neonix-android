package app.neonix.browser

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Bookmark(val url: String, val title: String)
data class HistoryEntry(val url: String, val title: String, val time: Long)
data class Shortcut(val title: String, val url: String)
data class DownloadEntry(val name: String, val uri: String, val size: Long, val time: Long, val mime: String)

val DEFAULT_SHORTCUTS = listOf(
    Shortcut("YouTube", "https://www.youtube.com"),
    Shortcut("Twitch", "https://www.twitch.tv"),
    Shortcut("Reddit", "https://www.reddit.com"),
    Shortcut("Instagram", "https://www.instagram.com"),
    Shortcut("Wikipedia", "https://it.wikipedia.org"),
    Shortcut("Discord", "https://discord.com/app"),
    Shortcut("TikTok", "https://www.tiktok.com"),
    Shortcut("Amazon", "https://www.amazon.it"),
)

/**
 * Dati di Neonix: impostazioni (SharedPreferences) e liste (file JSON nella memoria
 * privata dell'app). Le liste sono "osservabili" dall'interfaccia Compose.
 */
object Store {
    private lateinit var prefs: SharedPreferences
    private lateinit var dir: File

    val bookmarks = mutableStateListOf<Bookmark>()
    val history = mutableStateListOf<HistoryEntry>()
    val shortcuts = mutableStateListOf<Shortcut>()
    val downloads = mutableStateListOf<DownloadEntry>()

    // Impostazioni osservabili
    var searchEngine by mutableStateOf("google")
    var accent by mutableStateOf("cyber")
    var shieldEnabled by mutableStateOf(true)
    var restoreTabs by mutableStateOf(true)
    var ntShowLogo by mutableStateOf(true)
    var ntShowClock by mutableStateOf(true)
    var ntShowShortcuts by mutableStateOf(true)
    var ntTopSites by mutableStateOf(false) // false = le mie scorciatoie, true = più visitati
    var ntBackground by mutableStateOf("neonix") // "neonix" | "color"
    var ntColor by mutableStateOf(0xFF101A2BL)

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("neonix", Context.MODE_PRIVATE)
        dir = ctx.filesDir
        searchEngine = prefs.getString("searchEngine", "google")!!
        accent = prefs.getString("accent", "cyber")!!
        shieldEnabled = prefs.getBoolean("shield", true)
        restoreTabs = prefs.getBoolean("restoreTabs", true)
        ntShowLogo = prefs.getBoolean("ntShowLogo", true)
        ntShowClock = prefs.getBoolean("ntShowClock", true)
        ntShowShortcuts = prefs.getBoolean("ntShowShortcuts", true)
        ntTopSites = prefs.getBoolean("ntTopSites", false)
        ntBackground = prefs.getString("ntBackground", "neonix")!!
        ntColor = prefs.getLong("ntColor", 0xFF101A2BL)

        loadList("bookmarks.json") { Bookmark(it.getString("url"), it.optString("title")) }.let { bookmarks.addAll(it) }
        loadList("history.json") { HistoryEntry(it.getString("url"), it.optString("title"), it.optLong("time")) }.let { history.addAll(it) }
        loadList("downloads.json") { DownloadEntry(it.getString("name"), it.getString("uri"), it.optLong("size"), it.optLong("time"), it.optString("mime")) }.let { downloads.addAll(it) }
        val sc = loadList("shortcuts.json") { Shortcut(it.optString("title"), it.getString("url")) }
        shortcuts.addAll(if (File(dir, "shortcuts.json").exists()) sc else DEFAULT_SHORTCUTS)
    }

    fun saveSettings() {
        prefs.edit()
            .putString("searchEngine", searchEngine)
            .putString("accent", accent)
            .putBoolean("shield", shieldEnabled)
            .putBoolean("restoreTabs", restoreTabs)
            .putBoolean("ntShowLogo", ntShowLogo)
            .putBoolean("ntShowClock", ntShowClock)
            .putBoolean("ntShowShortcuts", ntShowShortcuts)
            .putBoolean("ntTopSites", ntTopSites)
            .putString("ntBackground", ntBackground)
            .putLong("ntColor", ntColor)
            .apply()
    }

    // ------------------------------------------------------------ preferiti

    fun isBookmarked(url: String) = bookmarks.any { it.url == url }

    fun toggleBookmark(url: String, title: String): Boolean {
        val existing = bookmarks.indexOfFirst { it.url == url }
        val added = existing < 0
        if (added) bookmarks.add(0, Bookmark(url, title.ifBlank { url })) else bookmarks.removeAt(existing)
        saveBookmarks()
        return added
    }

    fun removeBookmark(url: String) {
        bookmarks.removeAll { it.url == url }
        saveBookmarks()
    }

    private fun saveBookmarks() = saveList("bookmarks.json", bookmarks) { JSONObject().put("url", it.url).put("title", it.title) }

    // ------------------------------------------------------------ cronologia

    fun addHistory(url: String, title: String) {
        if (!url.startsWith("http")) return
        val last = history.firstOrNull()
        if (last != null && last.url == url) {
            history[0] = last.copy(title = title.ifBlank { last.title }, time = System.currentTimeMillis())
        } else {
            history.add(0, HistoryEntry(url, title.ifBlank { url }, System.currentTimeMillis()))
            while (history.size > 3000) history.removeAt(history.lastIndex)
        }
        saveHistory()
    }

    fun updateHistoryTitle(url: String, title: String) {
        val i = history.indexOfFirst { it.url == url }
        if (i >= 0 && title.isNotBlank() && history[i].title != title) {
            history[i] = history[i].copy(title = title)
            saveHistory()
        }
    }

    fun removeHistory(entry: HistoryEntry) {
        history.remove(entry)
        saveHistory()
    }

    fun clearHistory() {
        history.clear()
        saveHistory()
    }

    private fun saveHistory() = saveList("history.json", history) {
        JSONObject().put("url", it.url).put("title", it.title).put("time", it.time)
    }

    /** Siti più visitati (per la pagina Nuova scheda). */
    fun topSites(limit: Int = 8): List<Shortcut> {
        val counts = LinkedHashMap<String, Pair<Int, HistoryEntry>>()
        for (h in history) {
            val host = hostOf(h.url) ?: continue
            val cur = counts[host]
            counts[host] = if (cur == null) 1 to h else (cur.first + 1) to cur.second
        }
        val list = counts.entries.sortedByDescending { it.value.first }.take(limit).map { (host, v) ->
            val origin = runCatching { val u = java.net.URL(v.second.url); "${u.protocol}://${u.host}" }.getOrDefault("https://$host")
            Shortcut(v.second.title.split(" - ", " – ", " | ").first().take(30).ifBlank { host }, origin)
        }
        return list.ifEmpty { DEFAULT_SHORTCUTS.take(limit) }
    }

    // ------------------------------------------------------------ scorciatoie

    fun saveShortcuts() = saveList("shortcuts.json", shortcuts) { JSONObject().put("title", it.title).put("url", it.url) }

    fun resetShortcuts() {
        shortcuts.clear()
        shortcuts.addAll(DEFAULT_SHORTCUTS)
        saveShortcuts()
    }

    // ------------------------------------------------------------ download

    fun addDownload(d: DownloadEntry) {
        downloads.add(0, d)
        while (downloads.size > 200) downloads.removeAt(downloads.lastIndex)
        saveList("downloads.json", downloads) {
            JSONObject().put("name", it.name).put("uri", it.uri).put("size", it.size).put("time", it.time).put("mime", it.mime)
        }
    }

    fun clearDownloads() {
        downloads.clear()
        saveList("downloads.json", downloads) { JSONObject() }
    }

    // ------------------------------------------------------------ schede aperte

    fun saveTabs(urls: List<String>, active: Int) {
        val arr = JSONArray()
        urls.forEach { arr.put(it) }
        File(dir, "tabs.json").writeText(JSONObject().put("tabs", arr).put("active", active).toString())
    }

    fun loadTabs(): Pair<List<String>, Int> = runCatching {
        val o = JSONObject(File(dir, "tabs.json").readText())
        val arr = o.getJSONArray("tabs")
        (0 until arr.length()).map { arr.getString(it) } to o.optInt("active")
    }.getOrDefault(emptyList<String>() to 0)

    // ------------------------------------------------------------ utilità JSON

    private fun <T> loadList(name: String, parse: (JSONObject) -> T): List<T> = runCatching {
        val arr = JSONArray(File(dir, name).readText())
        (0 until arr.length()).mapNotNull { runCatching { parse(arr.getJSONObject(it)) }.getOrNull() }
    }.getOrDefault(emptyList())

    private fun <T> saveList(name: String, list: List<T>, toJson: (T) -> JSONObject) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        val tmp = File(dir, "$name.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(File(dir, name))
    }
}

fun hostOf(url: String): String? = runCatching {
    val u = java.net.URL(url)
    if (u.protocol != "http" && u.protocol != "https") null else u.host.removePrefix("www.")
}.getOrNull()
