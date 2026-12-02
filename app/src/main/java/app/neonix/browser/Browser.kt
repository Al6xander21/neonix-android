package app.neonix.browser

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.net.URLEncoder

val ENGINES = linkedMapOf(
    "google" to ("Google" to "https://www.google.com/search?q="),
    "duckduckgo" to ("DuckDuckGo" to "https://duckduckgo.com/?q="),
    "bing" to ("Bing" to "https://www.bing.com/search?q="),
    "brave" to ("Brave Search" to "https://search.brave.com/search?q="),
    "ecosia" to ("Ecosia" to "https://www.ecosia.org/search?q="),
)

fun engineName() = (ENGINES[Store.searchEngine] ?: ENGINES.getValue("google")).first

/** Trasforma quello che si scrive nella barra in un indirizzo o in una ricerca. */
fun toUrl(text: String): String? {
    val t = text.trim()
    if (t.isEmpty()) return null
    if (Regex("^(https?|file|about|data|view-source):", RegexOption.IGNORE_CASE).containsMatchIn(t)) return t
    if (Regex("^(localhost|\\d{1,3}(\\.\\d{1,3}){3})(:\\d+)?(/.*)?$", RegexOption.IGNORE_CASE).matches(t)) return "http://$t"
    if (!t.contains(' ') && Regex("^[^/?#]+\\.[a-z]{2,}(:\\d+)?([/?#].*)?$", RegexOption.IGNORE_CASE).matches(t)) return "https://$t"
    val engine = ENGINES[Store.searchEngine] ?: ENGINES.getValue("google")
    return engine.second + URLEncoder.encode(t, "UTF-8")
}

class BrowserTab(val id: Long, val session: GeckoSession, val parentId: Long?) {
    var url by mutableStateOf("")
    var title by mutableStateOf("Nuova scheda")
    var showNewTab by mutableStateOf(true)
    var progress by mutableIntStateOf(100)
    var loading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var secure by mutableStateOf(false)
    var desktop by mutableStateOf(false)
    var badge by mutableStateOf("") // numero di elementi bloccati da uBlock
    var thumbnail by mutableStateOf<Bitmap?>(null)
    var action: WebExtension.Action? = null
}

/** Finestre di dialogo chieste dai siti (avvisi, conferme, testo, menu a tendina). */
sealed class PendingPrompt {
    abstract val result: GeckoResult<PromptDelegate.PromptResponse>
    abstract fun dismiss()

    class Alert(val prompt: PromptDelegate.AlertPrompt, override val result: GeckoResult<PromptDelegate.PromptResponse>) : PendingPrompt() {
        override fun dismiss() { result.complete(prompt.dismiss()) }
    }
    class Confirm(val prompt: PromptDelegate.ButtonPrompt, override val result: GeckoResult<PromptDelegate.PromptResponse>) : PendingPrompt() {
        override fun dismiss() { result.complete(prompt.dismiss()) }
    }
    class Text(val prompt: PromptDelegate.TextPrompt, override val result: GeckoResult<PromptDelegate.PromptResponse>) : PendingPrompt() {
        override fun dismiss() { result.complete(prompt.dismiss()) }
    }
    class Choice(val prompt: PromptDelegate.ChoicePrompt, override val result: GeckoResult<PromptDelegate.PromptResponse>) : PendingPrompt() {
        override fun dismiss() { result.complete(prompt.dismiss()) }
    }
}

/** Ciò che il browser chiede all'interfaccia (implementato da MainActivity). */
interface BrowserHost {
    fun onFullScreen(on: Boolean)
    fun onContextMenu(tab: BrowserTab, element: GeckoSession.ContentDelegate.ContextElement)
    fun onDownload(response: WebResponse)
    fun onPrompt(prompt: PendingPrompt)
    fun onFilePrompt(prompt: PromptDelegate.FilePrompt, result: GeckoResult<PromptDelegate.PromptResponse>)
    fun openExternal(uri: String)
    fun showUblockPopup(session: GeckoSession)
    fun selectionDelegate(): GeckoSession.SelectionActionDelegate
}

class Browser(private val runtime: GeckoRuntime, private val host: BrowserHost) {
    val tabs = mutableStateListOf<BrowserTab>()
    var activeId by mutableStateOf(-1L)
        private set
    val active: BrowserTab? get() = tabs.firstOrNull { it.id == activeId }

    /** Chiamata quando cambia la scheda visibile (MainActivity aggancia la sessione alla vista). */
    var onActiveChanged: ((BrowserTab) -> Unit)? = null

    private var nextId = 1L
    private val closed = ArrayDeque<String>()
    private var defaultAction: WebExtension.Action? = null

    // ------------------------------------------------------------ schede

    fun newTab(url: String? = null, select: Boolean = true, parent: BrowserTab? = null, open: Boolean = true): BrowserTab {
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(false)
            .useTrackingProtection(true)
            .build()
        val session = GeckoSession(settings)
        val tab = BrowserTab(nextId++, session, parent?.id)
        attachDelegates(tab)
        if (open) session.open(runtime)
        val index = parent?.let { tabs.indexOf(it) + 1 } ?: tabs.size
        tabs.add(index.coerceIn(0, tabs.size), tab)
        hookUblock(tab)
        if (url != null) load(tab, url) else if (!open) tab.showNewTab = false
        if (select) select(tab)
        saveTabs()
        return tab
    }

    fun select(tab: BrowserTab) {
        if (tab.id == activeId) return
        active?.session?.let { it.setActive(false); it.setFocused(false) }
        activeId = tab.id
        tab.session.setActive(true)
        tab.session.setFocused(true)
        onActiveChanged?.invoke(tab)
        saveTabs()
    }

    fun close(tab: BrowserTab) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        if (!tab.showNewTab && tab.url.isNotBlank()) closed.addLast(tab.url)
        while (closed.size > 20) closed.removeFirst()
        tabs.removeAt(index)
        if (tab.session.isOpen) tab.session.close()
        if (tabs.isEmpty()) {
            activeId = -1
            newTab()
        } else if (tab.id == activeId) {
            activeId = -1
            val parent = tabs.firstOrNull { it.id == tab.parentId }
            select(parent ?: tabs[(index - 1).coerceAtLeast(0).coerceAtMost(tabs.lastIndex)])
        }
        saveTabs()
    }

    fun closeAll() {
        tabs.toList().forEach { if (it.session.isOpen) it.session.close() }
        tabs.clear()
        activeId = -1
        newTab()
    }

    fun reopenClosed(): Boolean {
        val url = closed.removeLastOrNull() ?: return false
        newTab(url)
        return true
    }

    fun load(tab: BrowserTab, url: String) {
        tab.showNewTab = false
        tab.url = url
        if (!tab.session.isOpen) tab.session.open(runtime)
        tab.session.loadUri(url)
    }

    fun goHome(tab: BrowserTab) {
        tab.showNewTab = true
        tab.title = "Nuova scheda"
        tab.badge = ""
    }

    fun toggleDesktop(tab: BrowserTab) {
        tab.desktop = !tab.desktop
        tab.session.settings.userAgentMode =
            if (tab.desktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        tab.session.settings.viewportMode =
            if (tab.desktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        tab.session.reload()
    }

    fun saveTabs() {
        val list = tabs.filter { !it.showNewTab && it.url.startsWith("http") }
        Store.saveTabs(list.map { it.url }, list.indexOfFirst { it.id == activeId }.coerceAtLeast(0))
    }

    fun restoreTabs() {
        val (urls, active) = Store.loadTabs()
        if (!Store.restoreTabs || urls.isEmpty()) {
            newTab()
            return
        }
        urls.forEachIndexed { i, u -> newTab(u, select = i == active) }
        if (active !in urls.indices) select(tabs.last())
    }

    // ------------------------------------------------------------ uBlock Origin

    fun onUblockReady(ext: WebExtension) {
        ext.setActionDelegate(object : WebExtension.ActionDelegate {
            override fun onBrowserAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
                if (session == null) defaultAction = action
            }
            override fun onTogglePopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? = openPopup()
            override fun onOpenPopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? = openPopup()
        })
        // Pagine di uBlock che aprono una scheda (es. il pannello di controllo)
        ext.tabDelegate = object : WebExtension.TabDelegate {
            override fun onNewTab(source: WebExtension, createDetails: WebExtension.CreateTabDetails): GeckoResult<GeckoSession>? {
                val tab = newTab(select = createDetails.active != false, open = false)
                return GeckoResult.fromValue(tab.session)
            }
        }
        tabs.forEach { hookUblock(it) }
    }

    private fun hookUblock(tab: BrowserTab) {
        val ext = NeonixApp.instance.ublock ?: return
        val controller = tab.session.webExtensionController
        controller.setActionDelegate(ext, object : WebExtension.ActionDelegate {
            override fun onBrowserAction(extension: WebExtension, session: GeckoSession?, action: WebExtension.Action) {
                tab.action = action
                tab.badge = action.badgeText ?: ""
            }
            override fun onTogglePopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? = openPopup()
            override fun onOpenPopup(extension: WebExtension, action: WebExtension.Action): GeckoResult<GeckoSession>? = openPopup()
        })
        controller.setTabDelegate(ext, object : WebExtension.SessionTabDelegate {
            override fun onCloseTab(source: WebExtension?, session: GeckoSession): GeckoResult<AllowOrDeny> {
                close(tab)
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }
            override fun onUpdateTab(extension: WebExtension, session: GeckoSession, details: WebExtension.UpdateTabDetails): GeckoResult<AllowOrDeny> {
                if (details.active == true) select(tab)
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }
        })
    }

    /** Apre il pannello di uBlock (pulsante scudo): blocchi della pagina e interruttore per il sito. */
    fun clickShield(tab: BrowserTab): Boolean {
        val action = tab.action ?: defaultAction ?: return false
        action.click()
        return true
    }

    private fun openPopup(): GeckoResult<GeckoSession> {
        val popup = GeckoSession()
        host.showUblockPopup(popup)
        return GeckoResult.fromValue(popup)
    }

    // ------------------------------------------------------------ collegamento al motore

    private fun attachDelegates(tab: BrowserTab) {
        val s = tab.session
        s.selectionActionDelegate = host.selectionDelegate()

        s.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                if (url == null || url == "about:blank") return
                tab.url = url
                tab.showNewTab = false
                Store.addHistory(url, tab.title)
                saveTabs()
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) { tab.canGoBack = canGoBack }
            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) { tab.canGoForward = canGoForward }

            override fun onLoadRequest(session: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<AllowOrDeny>? {
                val scheme = request.uri.substringBefore(':').lowercase()
                if (scheme in setOf("http", "https", "about", "data", "blob", "file", "javascript", "moz-extension", "resource")) return null
                host.openExternal(request.uri) // tel:, mailto:, intent:, app esterne
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val child = newTab(select = true, parent = tab, open = false)
                return GeckoResult.fromValue(child.session)
            }

            override fun onLoadError(session: GeckoSession, uri: String?, error: WebRequestError): GeckoResult<String>? =
                GeckoResult.fromValue(errorPage(uri ?: "", error))
        }

        s.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) { tab.loading = true; tab.progress = 5 }
            override fun onPageStop(session: GeckoSession, success: Boolean) { tab.loading = false; tab.progress = 100 }
            override fun onProgressChange(session: GeckoSession, progress: Int) { tab.progress = progress }
            override fun onSecurityChange(session: GeckoSession, securityInfo: GeckoSession.ProgressDelegate.SecurityInformation) {
                tab.secure = securityInfo.isSecure
            }
        }

        s.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                if (title.isNullOrBlank() || tab.showNewTab) return
                tab.title = title
                Store.updateHistoryTitle(tab.url, title)
            }
            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) { host.onFullScreen(fullScreen) }
            override fun onContextMenu(session: GeckoSession, screenX: Int, screenY: Int, element: GeckoSession.ContentDelegate.ContextElement) {
                host.onContextMenu(tab, element)
            }
            override fun onExternalResponse(session: GeckoSession, response: WebResponse) { host.onDownload(response) }
            override fun onCloseRequest(session: GeckoSession) { close(tab) }
            override fun onCrash(session: GeckoSession) { recover(tab) }
            override fun onKill(session: GeckoSession) { recover(tab) }
        }

        s.permissionDelegate = object : PermissionDelegate {
            override fun onContentPermissionRequest(session: GeckoSession, perm: PermissionDelegate.ContentPermission): GeckoResult<Int>? {
                // DRM (Prime Video, Netflix…), riproduzione automatica e memoria dei siti: consentiti.
                val allowed = perm.permission in setOf(
                    PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS,
                    PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
                    PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    PermissionDelegate.PERMISSION_PERSISTENT_STORAGE,
                    PermissionDelegate.PERMISSION_STORAGE_ACCESS,
                )
                return GeckoResult.fromValue(
                    if (allowed) PermissionDelegate.ContentPermission.VALUE_ALLOW else PermissionDelegate.ContentPermission.VALUE_DENY,
                )
            }
        }

        s.promptDelegate = object : PromptDelegate {
            override fun onAlertPrompt(session: GeckoSession, prompt: PromptDelegate.AlertPrompt): GeckoResult<PromptDelegate.PromptResponse>? =
                GeckoResult<PromptDelegate.PromptResponse>().also { host.onPrompt(PendingPrompt.Alert(prompt, it)) }
            override fun onButtonPrompt(session: GeckoSession, prompt: PromptDelegate.ButtonPrompt): GeckoResult<PromptDelegate.PromptResponse>? =
                GeckoResult<PromptDelegate.PromptResponse>().also { host.onPrompt(PendingPrompt.Confirm(prompt, it)) }
            override fun onTextPrompt(session: GeckoSession, prompt: PromptDelegate.TextPrompt): GeckoResult<PromptDelegate.PromptResponse>? =
                GeckoResult<PromptDelegate.PromptResponse>().also { host.onPrompt(PendingPrompt.Text(prompt, it)) }
            override fun onChoicePrompt(session: GeckoSession, prompt: PromptDelegate.ChoicePrompt): GeckoResult<PromptDelegate.PromptResponse>? =
                GeckoResult<PromptDelegate.PromptResponse>().also { host.onPrompt(PendingPrompt.Choice(prompt, it)) }
            override fun onFilePrompt(session: GeckoSession, prompt: PromptDelegate.FilePrompt): GeckoResult<PromptDelegate.PromptResponse>? =
                GeckoResult<PromptDelegate.PromptResponse>().also { host.onFilePrompt(prompt, it) }
        }
    }

    private fun recover(tab: BrowserTab) {
        runCatching { if (tab.session.isOpen) tab.session.close() }
        tab.session.open(runtime)
        if (!tab.showNewTab && tab.url.isNotBlank()) tab.session.loadUri(tab.url)
        if (tab.id == activeId) onActiveChanged?.invoke(tab)
    }

    private fun errorPage(uri: String, error: WebRequestError): String {
        val host = hostOf(uri) ?: uri
        val reason = when (error.code) {
            WebRequestError.ERROR_UNKNOWN_HOST -> "Il sito non esiste o non è raggiungibile."
            WebRequestError.ERROR_CONNECTION_REFUSED, WebRequestError.ERROR_NET_TIMEOUT -> "Il sito non risponde."
            WebRequestError.ERROR_OFFLINE -> "Sei offline: controlla la connessione."
            WebRequestError.ERROR_SECURITY_SSL, WebRequestError.ERROR_SECURITY_BAD_CERT -> "La connessione al sito non è sicura."
            else -> "Si è verificato un problema di rete."
        }
        val safeHost = host.replace("<", "&lt;").replace(">", "&gt;")
        val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><meta charset="utf-8">
            <style>body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#0b0b12;color:#ececf6;font-family:sans-serif}
            .c{padding:28px;max-width:420px}h1{font-size:22px;margin:0 0 10px}p{color:#a9a9c0;line-height:1.5}
            a{display:inline-block;margin-top:14px;padding:12px 22px;border-radius:22px;background:linear-gradient(90deg,#00f0ff,#7a5cff,#ff2bd6);color:#07070c;font-weight:700;text-decoration:none}</style>
            </head><body><div class="c"><h1>Impossibile raggiungere il sito</h1><p><b>$safeHost</b><br>$reason</p>
            <a href="javascript:location.reload()">Riprova</a></div></body></html>"""
        return "data:text/html;base64," + Base64.encodeToString(html.toByteArray(), Base64.NO_WRAP)
    }
}
