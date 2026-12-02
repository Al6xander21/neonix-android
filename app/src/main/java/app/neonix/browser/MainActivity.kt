package app.neonix.browser

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import app.neonix.browser.ui.BrowserScreen
import app.neonix.browser.ui.NeonixTheme
import kotlinx.coroutines.launch
import org.mozilla.geckoview.BasicSelectionActionDelegate
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebResponse

enum class Overlay { NONE, TABS, BOOKMARKS, HISTORY, DOWNLOADS, SETTINGS, CUSTOMIZE }

/** Stato dell'interfaccia che non appartiene a una singola scheda. */
class UiState {
    var fullscreen by mutableStateOf(false)
    var overlay by mutableStateOf(Overlay.NONE)
    var contextMenu by mutableStateOf<Pair<BrowserTab, GeckoSession.ContentDelegate.ContextElement>?>(null)
    var prompt by mutableStateOf<PendingPrompt?>(null)
    var ublockPopup by mutableStateOf<GeckoSession?>(null)
    var findOpen by mutableStateOf(false)
    var update by mutableStateOf<Updater.Release?>(null)
    var updateProgress by mutableFloatStateOf(-1f)
}

class MainActivity : ComponentActivity(), BrowserHost {

    lateinit var browser: Browser
    lateinit var geckoView: GeckoView
    val ui = UiState()
    private val handler = Handler(Looper.getMainLooper())

    private var pendingFile: Pair<PromptDelegate.FilePrompt, GeckoResult<PromptDelegate.PromptResponse>>? = null
    private val pickFiles = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val (prompt, result) = pendingFile ?: return@registerForActivityResult
        pendingFile = null
        result.complete(
            when {
                uris.isEmpty() -> prompt.dismiss()
                prompt.type == PromptDelegate.FilePrompt.Type.MULTIPLE -> prompt.confirm(this, uris.toTypedArray())
                else -> prompt.confirm(this, uris.first())
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = NeonixApp.instance
        geckoView = GeckoView(this)
        browser = Browser(app.runtime, this)
        browser.onActiveChanged = { attach(it) }
        app.onUblockReady = { browser.onUblockReady(it) }
        app.ublock?.let { browser.onUblockReady(it) }

        browser.restoreTabs()
        handleIntent(intent)

        setContent {
            NeonixTheme(Store.accent) {
                BrowserScreen(this, browser, ui, geckoView)
            }
        }

        lifecycleScope.launch { ui.update = Updater.check() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val url = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_WEB_SEARCH -> intent.getStringExtra("query")?.let { toUrl(it) }
            else -> null
        } ?: return
        browser.newTab(url)
    }

    /** Mostra la sessione della scheda nella vista. Se la sessione si sta ancora aprendo, riprova a breve. */
    private fun attach(tab: BrowserTab, attempt: Int = 0) {
        if (!tab.session.isOpen) {
            if (attempt < 50) handler.postDelayed({ if (browser.active === tab) attach(tab, attempt + 1) }, 40)
            return
        }
        if (geckoView.session !== tab.session) {
            geckoView.releaseSession()
            geckoView.setSession(tab.session)
        }
    }

    override fun onPause() {
        super.onPause()
        browser.saveTabs()
    }

    // ------------------------------------------------------------ BrowserHost

    override fun onFullScreen(on: Boolean) {
        ui.fullscreen = on
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onContextMenu(tab: BrowserTab, element: GeckoSession.ContentDelegate.ContextElement) {
        if (element.linkUri != null || element.srcUri != null) ui.contextMenu = tab to element
    }

    override fun onDownload(response: WebResponse) {
        toast("Download avviato…")
        lifecycleScope.launch {
            val entry = Downloads.save(this@MainActivity, response)
            if (entry == null) {
                toast("Download non riuscito")
            } else {
                Store.addDownload(entry)
                toast("✔ Scaricato: ${entry.name}")
            }
        }
    }

    override fun onPrompt(prompt: PendingPrompt) {
        ui.prompt?.dismiss()
        ui.prompt = prompt
    }

    override fun onFilePrompt(prompt: PromptDelegate.FilePrompt, result: GeckoResult<PromptDelegate.PromptResponse>) {
        pendingFile?.let { (p, r) -> r.complete(p.dismiss()) }
        pendingFile = prompt to result
        val mime = prompt.mimeTypes?.firstOrNull()?.takeIf { it.contains('/') } ?: "*/*"
        runCatching { pickFiles.launch(mime) }.onFailure {
            pendingFile = null
            result.complete(prompt.dismiss())
        }
    }

    override fun openExternal(uri: String) {
        runCatching {
            val intent = if (uri.startsWith("intent:")) Intent.parseUri(uri, Intent.URI_INTENT_SCHEME) else Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            intent.addCategory(Intent.CATEGORY_BROWSABLE)
            startActivity(intent)
        }.onFailure {
            if (it is ActivityNotFoundException) toast("Nessuna app può aprire questo link")
        }
    }

    override fun showUblockPopup(session: GeckoSession) {
        ui.ublockPopup = session
    }

    override fun selectionDelegate(): GeckoSession.SelectionActionDelegate = BasicSelectionActionDelegate(this)

    fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    fun share(url: String, title: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url).putExtra(Intent.EXTRA_SUBJECT, title)
        startActivity(Intent.createChooser(send, "Condividi"))
    }

    fun installUpdate() {
        val release = ui.update ?: return
        if (ui.updateProgress >= 0f) return
        ui.updateProgress = 0f
        lifecycleScope.launch {
            runCatching {
                val apk = Updater.download(this@MainActivity, release) { p -> handler.post { ui.updateProgress = p } }
                ui.updateProgress = -1f
                if (!Updater.install(this@MainActivity, apk)) {
                    toast("Consenti a Neonix di installare app, poi premi di nuovo Aggiorna")
                }
            }.onFailure {
                ui.updateProgress = -1f
                toast("Download dell'aggiornamento non riuscito")
            }
        }
    }
}
