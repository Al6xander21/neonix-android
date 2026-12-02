package app.neonix.browser

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val UA = "Mozilla/5.0 (Android 14; Mobile; rv:150.0) Gecko/150.0 Firefox/150.0"

private fun open(url: String, timeoutMs: Int = 7000): HttpURLConnection =
    (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = timeoutMs
        readTimeout = timeoutMs
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", UA)
    }

// ============================================================== icone dei siti

/**
 * Icona più nitida di un sito, chiesta al sito stesso (nessun servizio di terzi):
 * apple-touch-icon, poi l'icona più grande dichiarata nella pagina, poi favicon.ico.
 */
object IconLoader {
    private val memory = LruCache<String, Bitmap>(80)

    suspend fun load(ctx: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
        val host = hostOf(url) ?: return@withContext null
        memory.get(host)?.let { return@withContext it }
        val file = File(ctx.cacheDir, "icons/$host.png")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.path)?.let { memory.put(host, it); return@withContext it }
        }
        val origin = runCatching { URL(url).let { "${it.protocol}://${it.host}" } }.getOrNull() ?: return@withContext null
        var best: Bitmap? = null
        val candidates = sequence {
            yield("$origin/apple-touch-icon.png")
            yieldAll(iconsFromHtml(origin))
            yield("$origin/favicon.ico")
        }
        for (candidate in candidates) {
            val bmp = runCatching { fetchBitmap(candidate) }.getOrNull() ?: continue
            if (best == null || bmp.width > best!!.width) best = bmp
            if (bmp.width >= 96) break
        }
        val result = best ?: return@withContext null
        runCatching {
            file.parentFile?.mkdirs()
            file.outputStream().use { result.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        memory.put(host, result)
        result
    }

    private fun fetchBitmap(url: String): Bitmap? {
        val conn = open(url)
        return try {
            if (conn.responseCode != 200) null
            else conn.inputStream.use { BitmapFactory.decodeStream(it) }?.takeIf { it.width >= 16 }
        } finally {
            conn.disconnect()
        }
    }

    private fun iconsFromHtml(origin: String): List<String> = runCatching {
        val conn = open("$origin/")
        val html = try { conn.inputStream.bufferedReader().use { it.readText().take(400_000) } } finally { conn.disconnect() }
        val base = conn.url.toString()
        Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html).mapNotNull { m ->
            val tag = m.value
            fun attr(name: String) = Regex("\\b$name\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1) ?: ""
            val rel = attr("rel").lowercase()
            val href = attr("href")
            if (href.isBlank() || !rel.contains("icon") || rel.contains("mask-icon") || href.endsWith(".svg")) return@mapNotNull null
            val size = Regex("\\d+").findAll(attr("sizes")).map { it.value.toInt() }.maxOrNull() ?: if (rel.contains("apple")) 180 else 16
            size to URL(URL(base), href).toString()
        }.sortedByDescending { it.first }.map { it.second }.toList()
    }.getOrDefault(emptyList())
}

// ============================================================== download

object Downloads {
    /** Salva un file scaricato da un sito nella cartella Download del telefono. */
    suspend fun save(ctx: Context, response: WebResponse): DownloadEntry? = withContext(Dispatchers.IO) {
        val body = response.body ?: return@withContext null
        fun header(name: String) = response.headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        val mime = header("Content-Type")?.substringBefore(';')?.trim()?.ifBlank { null }
        val name = URLUtil.guessFileName(response.uri, header("Content-Disposition"), mime)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime ?: "application/octet-stream")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        val size = try {
            resolver.openOutputStream(uri)!!.use { out -> body.use { it.copyTo(out) } }
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            return@withContext null
        }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        DownloadEntry(name, uri.toString(), size, System.currentTimeMillis(), mime ?: "")
    }

    fun openFile(ctx: Context, d: DownloadEntry) {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(d.uri), d.mime.ifBlank { "*/*" })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(Intent.createChooser(intent, d.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

// ============================================================== aggiornamenti

object Updater {
    const val REPO = "Al6xander21/neonix-android"

    data class Release(val version: String, val apkUrl: String, val notes: String)

    /** Controlla su GitHub se c'è una versione più recente di quella installata. */
    suspend fun check(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = open("https://api.github.com/repos/$REPO/releases/latest")
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val json = try { conn.inputStream.bufferedReader().use { it.readText() } } finally { conn.disconnect() }
            val o = JSONObject(json)
            val version = o.getString("tag_name").removePrefix("v")
            val assets = o.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") }
                ?: return@runCatching null
            if (!isNewer(version, BuildConfig.VERSION_NAME)) return@runCatching null
            Release(version, apk.getString("browser_download_url"), o.optString("body"))
        }.getOrNull()
    }

    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    suspend fun download(ctx: Context, release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "Neonix-${release.version}.apk")
        val conn = open(release.apkUrl, 30000)
        try {
            val total = conn.contentLengthLong.coerceAtLeast(1)
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        file
    }

    /** Avvia l'installazione (Android chiede conferma). Se serve, apre il permesso "app sconosciute". */
    fun install(ctx: Context, apk: File): Boolean {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", apk)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }
}
