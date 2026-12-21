package app.neonix.browser.ui

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.neonix.browser.Browser
import app.neonix.browser.BrowserTab
import app.neonix.browser.MainActivity
import app.neonix.browser.NeonixApp
import app.neonix.browser.Overlay
import app.neonix.browser.PendingPrompt
import app.neonix.browser.R
import app.neonix.browser.Store
import app.neonix.browser.UiState
import app.neonix.browser.engineName
import app.neonix.browser.hostOf
import app.neonix.browser.toUrl
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.PromptDelegate
import org.mozilla.geckoview.GeckoView

@Composable
fun BrowserScreen(activity: MainActivity, browser: Browser, ui: UiState, geckoView: GeckoView) {
    val tab = browser.active
    var editing by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    BackHandler {
        when {
            ui.fullscreen -> tab?.session?.exitFullScreen()
            ui.overlay != Overlay.NONE -> ui.overlay = Overlay.NONE
            ui.findOpen -> { ui.findOpen = false; tab?.session?.finder?.clear() }
            editing -> { editing = false; focus.clearFocus() }
            tab == null -> activity.finish()
            !tab.showNewTab && tab.canGoBack -> tab.session.goBack()
            tab.parentId != null && browser.tabs.size > 1 -> browser.close(tab)
            !tab.showNewTab -> browser.goHome(tab)
            else -> activity.moveTaskToBack(true)
        }
    }

    Box(Modifier.fillMaxSize().background(Neo.frame)) {
        Column(Modifier.fillMaxSize().then(if (ui.fullscreen) Modifier else Modifier.statusBarsPadding().navigationBarsPadding().imePadding())) {
            if (!ui.fullscreen && tab != null) {
                TopBar(activity, browser, ui, tab, editing, onEditing = { editing = it })
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                AndroidView(factory = { geckoView }, modifier = Modifier.fillMaxSize())
                if (tab != null && tab.showNewTab && !editing) {
                    NewTabPage(browser, tab, ui, onSearchClick = { editing = true })
                }
                if (editing && tab != null) {
                    Suggestions(query = remember { mutableStateOf("") }.value, browser = browser, tab = tab, onDone = { editing = false; focus.clearFocus() })
                }
                if (ui.findOpen && tab != null) FindBar(tab, ui)
            }
        }

        // Pannelli a tutto schermo
        AnimatedVisibility(ui.overlay == Overlay.TABS, enter = fadeIn() + slideInVertically { it / 8 }, exit = fadeOut() + slideOutVertically { it / 8 }) {
            TabSwitcher(browser, ui)
        }
        AnimatedVisibility(ui.overlay in setOf(Overlay.BOOKMARKS, Overlay.HISTORY, Overlay.DOWNLOADS, Overlay.SETTINGS, Overlay.CUSTOMIZE),
            enter = fadeIn() + slideInVertically { it / 6 }, exit = fadeOut() + slideOutVertically { it / 6 }) {
            Panels(activity, browser, ui)
        }

        ui.contextMenu?.let { (t, el) -> ContextMenuSheet(activity, browser, ui, t, el) }
        ui.prompt?.let { PromptDialog(it) { ui.prompt = null } }
        ui.ublockPopup?.let { UblockPopupSheet(activity, it) { ui.ublockPopup = null } }
    }
}

// ============================================================== barra superiore

private var addressText by mutableStateOf(TextFieldValue(""))

@Composable
private fun TopBar(activity: MainActivity, browser: Browser, ui: UiState, tab: BrowserTab, editing: Boolean, onEditing: (Boolean) -> Unit) {
    val accent = LocalAccent.current
    val focusRequester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var menu by remember { mutableStateOf(false) }
    // Il campo appena creato segnala subito "senza cursore", prima di riceverlo: va ignorato,
    // altrimenti la barra si richiude nell'istante in cui la tocchi.
    var hadFocus by remember { mutableStateOf(false) }

    LaunchedEffect(editing) {
        if (editing) {
            hadFocus = false
            val current = if (tab.showNewTab) "" else tab.url
            addressText = TextFieldValue(current, TextRange(0, current.length))
            withFrameNanos { } // il campo è sullo schermo
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    Column(Modifier.background(Neo.toolbar)) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Barra indirizzi a pillola
            Row(
                Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(21.dp))
                    .background(if (editing) Neo.popover else Neo.surface)
                    .then(if (editing) Modifier.border(1.5.dp, accent.a1.copy(alpha = .7f), RoundedCornerShape(21.dp)) else Modifier)
                    .clickable(enabled = !editing) { onEditing(true) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val iconRes = when {
                    editing || tab.showNewTab -> null
                    tab.secure -> R.drawable.ic_lock
                    else -> R.drawable.ic_globe
                }
                if (iconRes != null) Icon(painterResource(iconRes), null, tint = Neo.text2, modifier = Modifier.size(16.dp))
                else Icon(Icons.Default.Search, null, tint = Neo.text3, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                if (editing) {
                    BasicTextField(
                        value = addressText,
                        onValueChange = { addressText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Neo.text, fontSize = 15.sp),
                        cursorBrush = SolidColor(accent.a1),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            toUrl(addressText.text)?.let { browser.load(tab, it) }
                            onEditing(false)
                            focus.clearFocus()
                        }),
                        modifier = Modifier.weight(1f).focusRequester(focusRequester).onFocusChanged { if (it.isFocused) hadFocus = true else if (hadFocus && editing) onEditing(false) },
                        decorationBox = { inner ->
                            if (addressText.text.isEmpty()) Text("Cerca con ${engineName()} o digita un URL", color = Neo.text3, fontSize = 15.sp, maxLines = 1)
                            inner()
                        },
                    )
                    if (addressText.text.isNotEmpty()) {
                        Icon(Icons.Default.Close, "Cancella", tint = Neo.text2, modifier = Modifier.size(20.dp).clickable { addressText = TextFieldValue("") })
                    }
                } else {
                    Text(
                        text = if (tab.showNewTab) "Cerca con ${engineName()} o digita un URL" else (hostOf(tab.url) ?: tab.url),
                        color = if (tab.showNewTab) Neo.text3 else Neo.text,
                        fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!editing) {
                ShieldButton(browser, tab)
                TabsButton(browser.tabs.size) {
                    captureThumbnail(activity, tab)
                    ui.overlay = Overlay.TABS
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, "Menu", tint = Neo.text2)
                        if (ui.update != null) Box(Modifier.size(8.dp).offset(8.dp, (-8).dp).clip(CircleShape).background(accent.a1))
                    }
                    MainMenu(activity, browser, ui, tab, menu) { menu = false }
                }
            }
        }
        // Barra di caricamento neon
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (tab.loading && !tab.showNewTab) {
                Box(Modifier.fillMaxWidth(tab.progress.coerceIn(5, 100) / 100f).height(2.dp).background(accent.horizontal))
            }
        }
    }
}

private fun captureThumbnail(activity: MainActivity, tab: BrowserTab) {
    if (tab.showNewTab) return
    runCatching {
        activity.geckoView.capturePixels().accept({ bmp ->
            if (bmp != null) {
                val w = 360
                val h = (bmp.height * w / bmp.width.coerceAtLeast(1)).coerceAtLeast(1)
                tab.thumbnail = android.graphics.Bitmap.createScaledBitmap(bmp, w, h, true)
            }
        }, { })
    }
}

@Composable
private fun ShieldButton(browser: Browser, tab: BrowserTab) {
    val accent = LocalAccent.current
    val on = Store.shieldEnabled && NeonixApp.instance.ublock != null
    Box(Modifier.size(44.dp).clip(CircleShape).clickable {
        if (!browser.clickShield(tab)) (browser.active?.let { _ -> }) // pannello non ancora pronto
    }, contentAlignment = Alignment.Center) {
        Icon(
            painterResource(if (on) R.drawable.ic_shield else R.drawable.ic_shield_off), "Scudo",
            tint = if (on) accent.a1 else Neo.text3, modifier = Modifier.size(22.dp),
        )
        if (on && tab.badge.isNotBlank() && !tab.showNewTab) {
            Text(
                tab.badge, color = Color(0xFF06060A), fontSize = 9.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).offset((-4).dp, (-6).dp).clip(RoundedCornerShape(7.dp))
                    .background(accent.a1).padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun TabsButton(count: Int, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(22.dp).border(1.8.dp, Neo.text2, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(if (count > 99) ":D" else count.toString(), color = Neo.text, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun MainMenu(activity: MainActivity, browser: Browser, ui: UiState, tab: BrowserTab, expanded: Boolean, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = Neo.popover) {
        // Riga rapida: avanti, preferito, ricarica
        Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(enabled = tab.canGoForward, onClick = { tab.session.goForward(); onDismiss() }) { Icon(Icons.Default.ArrowForward, "Avanti", tint = if (tab.canGoForward) Neo.text else Neo.text3) }
            val starred = !tab.showNewTab && Store.isBookmarked(tab.url)
            IconButton(enabled = !tab.showNewTab, onClick = {
                val added = Store.toggleBookmark(tab.url, tab.title)
                activity.toast(if (added) "★ Aggiunto ai preferiti" else "Rimosso dai preferiti")
                onDismiss()
            }) { Icon(painterResource(if (starred) R.drawable.ic_star else R.drawable.ic_star_outline), "Preferito", tint = if (starred) Color(0xFFFFD23F) else Neo.text) }
            IconButton(enabled = !tab.showNewTab, onClick = { tab.session.reload(); onDismiss() }) { Icon(Icons.Default.Refresh, "Ricarica", tint = Neo.text) }
            IconButton(enabled = !tab.showNewTab, onClick = { activity.share(tab.url, tab.title); onDismiss() }) { Icon(Icons.Default.Share, "Condividi", tint = Neo.text) }
        }
        HorizontalDivider(color = Neo.surface2)
        ui.update?.let { rel ->
            MenuRow(R.drawable.ic_download, if (ui.updateProgress >= 0) "Scarico l'aggiornamento… ${(ui.updateProgress * 100).toInt()}%" else "Aggiorna Neonix ${rel.version}", highlight = true) {
                activity.installUpdate(); onDismiss()
            }
            HorizontalDivider(color = Neo.surface2)
        }
        MenuRow(R.drawable.ic_open_tab, "Nuova scheda") { browser.newTab(); onDismiss() }
        MenuRow(R.drawable.ic_restore, "Riapri scheda chiusa") { if (!browser.reopenClosed()) activity.toast("Nessuna scheda chiusa di recente"); onDismiss() }
        MenuRow(R.drawable.ic_star_outline, "Preferiti") { ui.overlay = Overlay.BOOKMARKS; onDismiss() }
        MenuRow(R.drawable.ic_history, "Cronologia") { ui.overlay = Overlay.HISTORY; onDismiss() }
        MenuRow(R.drawable.ic_download, "Download") { ui.overlay = Overlay.DOWNLOADS; onDismiss() }
        HorizontalDivider(color = Neo.surface2)
        MenuRow(null, "Trova nella pagina", icon = Icons.Default.Search, enabled = !tab.showNewTab) { ui.findOpen = true; onDismiss() }
        MenuRow(R.drawable.ic_desktop, if (tab.desktop) "Versione mobile del sito" else "Versione desktop del sito", enabled = !tab.showNewTab) { browser.toggleDesktop(tab); onDismiss() }
        HorizontalDivider(color = Neo.surface2)
        MenuRow(null, "Impostazioni", icon = Icons.Default.Settings) { ui.overlay = Overlay.SETTINGS; onDismiss() }
    }
}

@Composable
fun MenuRow(res: Int?, label: String, icon: ImageVector? = null, enabled: Boolean = true, highlight: Boolean = false, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val color = when {
        !enabled -> Neo.text3
        highlight -> accent.a1
        else -> Neo.text
    }
    DropdownMenuItem(
        text = { Text(label, color = color, fontSize = 15.sp) },
        onClick = onClick,
        enabled = enabled,
        leadingIcon = {
            if (res != null) Icon(painterResource(res), null, tint = if (highlight) accent.a1 else Neo.text2, modifier = Modifier.size(20.dp))
            else if (icon != null) Icon(icon, null, tint = Neo.text2, modifier = Modifier.size(20.dp))
        },
    )
}

// ============================================================== suggerimenti

@Composable
private fun Suggestions(query: String, browser: Browser, tab: BrowserTab, onDone: () -> Unit) {
    val q = addressText.text.trim()
    val items = remember(q) {
        if (q.isEmpty()) emptyList()
        else {
            val ql = q.lowercase()
            val seen = HashSet<String>()
            val list = mutableListOf<Triple<String, String, Int>>() // titolo, url, icona
            Store.bookmarks.filter { it.url.lowercase().contains(ql) || it.title.lowercase().contains(ql) }.take(3)
                .forEach { if (seen.add(it.url)) list += Triple(it.title, it.url, R.drawable.ic_star_outline) }
            Store.history.filter { it.url.lowercase().contains(ql) || it.title.lowercase().contains(ql) }.take(8)
                .forEach { if (seen.add(it.url) && list.size < 7) list += Triple(it.title, it.url, R.drawable.ic_history) }
            list
        }
    }
    Column(Modifier.fillMaxSize().background(Neo.bg)) {
        if (q.isNotEmpty()) {
            val target = toUrl(q)
            SuggestionRow(icon = null, title = q, sub = if (target?.startsWith("http") == true && !target.contains("?q=")) "Vai al sito" else "Cerca con ${engineName()}") {
                target?.let { browser.load(tab, it) }; onDone()
            }
        }
        LazyColumn {
            items(items) { (title, url, icon) ->
                SuggestionRow(icon, title, url.removePrefix("https://").removePrefix("www.")) { browser.load(tab, url); onDone() }
            }
        }
    }
}

@Composable
private fun SuggestionRow(icon: Int?, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(painterResource(icon), null, tint = Neo.text3, modifier = Modifier.size(18.dp))
        else Icon(Icons.Default.Search, null, tint = LocalAccent.current.a1, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Neo.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Neo.text3, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ============================================================== trova nella pagina

@Composable
private fun FindBar(tab: BrowserTab, ui: UiState) {
    var text by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    fun find(next: Boolean, backwards: Boolean = false) {
        val flags = if (backwards) GeckoSession.FINDER_FIND_BACKWARDS else 0
        tab.session.finder.find(if (next) null else text, flags).accept({ r ->
            count = if (r == null || r.total == 0) "0/0" else "${r.current}/${r.total}"
        }, { })
    }
    Row(
        Modifier.fillMaxWidth().background(Neo.popover).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = text,
            onValueChange = { text = it; if (it.isNotEmpty()) find(false) else { tab.session.finder.clear(); count = "" } },
            singleLine = true,
            textStyle = TextStyle(color = Neo.text, fontSize = 15.sp),
            cursorBrush = SolidColor(LocalAccent.current.a1),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { find(true) }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            decorationBox = { inner -> if (text.isEmpty()) Text("Trova nella pagina", color = Neo.text3, fontSize = 15.sp); inner() },
        )
        Text(count, color = Neo.text3, fontSize = 12.sp)
        IconButton(onClick = { find(true, backwards = true) }) { Icon(Icons.Default.KeyboardArrowUp, "Precedente", tint = Neo.text2) }
        IconButton(onClick = { find(true) }) { Icon(Icons.Default.KeyboardArrowDown, "Successivo", tint = Neo.text2) }
        IconButton(onClick = { ui.findOpen = false; tab.session.finder.clear() }) { Icon(Icons.Default.Close, "Chiudi", tint = Neo.text2) }
    }
}

// ============================================================== menu dei link (pressione lunga)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextMenuSheet(activity: MainActivity, browser: Browser, ui: UiState, tab: BrowserTab, el: GeckoSession.ContentDelegate.ContextElement) {
    val link = el.linkUri
    val src = el.srcUri
    val isImage = el.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE
    val close = { ui.contextMenu = null }
    ModalBottomSheet(onDismissRequest = close, containerColor = Neo.popover, sheetState = rememberModalBottomSheetState()) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text((link ?: src ?: "").take(120), color = Neo.text3, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            if (link != null) {
                SheetRow("Apri in una nuova scheda") { browser.newTab(link, parent = tab); close() }
                SheetRow("Apri in background") { browser.newTab(link, select = false, parent = tab); activity.toast("Aperto in una nuova scheda"); close() }
                SheetRow("Copia link") { copy(activity, link); close() }
                SheetRow("Condividi link") { activity.share(link, el.title ?: link); close() }
            }
            if (isImage && src != null) {
                SheetRow("Apri immagine in una nuova scheda") { browser.newTab(src, parent = tab); close() }
                SheetRow("Scarica immagine") { downloadUrl(activity, src); close() }
                SheetRow("Copia indirizzo immagine") { copy(activity, src); close() }
            }
        }
    }
}

@Composable
fun SheetRow(label: String, color: Color = Neo.text, onClick: () -> Unit) {
    Text(label, color = color, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp))
}

private fun copy(activity: MainActivity, text: String) {
    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("link", text))
    activity.toast("Copiato")
}

private fun downloadUrl(activity: MainActivity, url: String) {
    if (!url.startsWith("http")) { activity.toast("Questa immagine non si può scaricare"); return }
    val name = URLUtil.guessFileName(url, null, null)
    val req = DownloadManager.Request(Uri.parse(url))
        .setTitle(name)
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
    (activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
    activity.toast("Download avviato: $name")
}

// ============================================================== finestre dei siti

@Composable
private fun PromptDialog(p: PendingPrompt, onClose: () -> Unit) {
    val finish = { response: PromptDelegate.PromptResponse -> p.result.complete(response); onClose() }
    val cancel = { p.dismiss(); onClose() }
    when (p) {
        is PendingPrompt.Alert -> AlertDialog(
            onDismissRequest = cancel, containerColor = Neo.popover,
            title = p.prompt.title?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
            text = { Text(p.prompt.message ?: "") },
            confirmButton = { TextButton(onClick = { finish(p.prompt.dismiss()) }) { Text("OK") } },
        )
        is PendingPrompt.Confirm -> AlertDialog(
            onDismissRequest = cancel, containerColor = Neo.popover,
            title = p.prompt.title?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
            text = { Text(p.prompt.message ?: "") },
            confirmButton = { TextButton(onClick = { finish(p.prompt.confirm(PromptDelegate.ButtonPrompt.Type.POSITIVE)) }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { finish(p.prompt.confirm(PromptDelegate.ButtonPrompt.Type.NEGATIVE)) }) { Text("Annulla") } },
        )
        is PendingPrompt.Text -> {
            var value by remember { mutableStateOf(p.prompt.defaultValue ?: "") }
            AlertDialog(
                onDismissRequest = cancel, containerColor = Neo.popover,
                title = p.prompt.title?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                text = {
                    Column {
                        p.prompt.message?.let { Text(it) }
                        OutlinedTextField(value, { value = it }, singleLine = true, modifier = Modifier.padding(top = 8.dp))
                    }
                },
                confirmButton = { TextButton(onClick = { finish(p.prompt.confirm(value)) }) { Text("OK") } },
                dismissButton = { TextButton(onClick = cancel) { Text("Annulla") } },
            )
        }
        is PendingPrompt.Choice -> ChoiceDialog(p, finish, cancel)
    }
}

@Composable
private fun ChoiceDialog(p: PendingPrompt.Choice, finish: (PromptDelegate.PromptResponse) -> Unit, cancel: () -> Unit) {
    // Appiattisce i gruppi (<optgroup>) in un'unica lista
    val flat = remember {
        val out = mutableListOf<PromptDelegate.ChoicePrompt.Choice>()
        fun walk(arr: Array<PromptDelegate.ChoicePrompt.Choice>) {
            for (c in arr) if (c.items != null) walk(c.items!!) else if (!c.separator) out += c
        }
        walk(p.prompt.choices)
        out
    }
    val multiple = p.prompt.type == PromptDelegate.ChoicePrompt.Type.MULTIPLE
    val selected = remember { mutableStateListOf<String>().apply { addAll(flat.filter { it.selected }.map { it.id }) } }
    AlertDialog(
        onDismissRequest = cancel, containerColor = Neo.popover,
        title = p.prompt.title?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(flat) { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !c.disabled) {
                            if (multiple) { if (c.id in selected) selected.remove(c.id) else selected.add(c.id) }
                            else finish(p.prompt.confirm(c))
                        }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (multiple) Checkbox(checked = c.id in selected, onCheckedChange = null)
                        Text(c.label, color = if (c.disabled) Neo.text3 else if (c.selected && !multiple) LocalAccent.current.a1 else Neo.text, fontSize = 15.sp,
                            modifier = Modifier.padding(start = if (multiple) 8.dp else 0.dp))
                    }
                }
            }
        },
        confirmButton = {
            if (multiple) TextButton(onClick = { finish(p.prompt.confirm(flat.filter { it.id in selected }.toTypedArray())) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = cancel) { Text("Annulla") } },
    )
}

// ============================================================== pannello di uBlock

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UblockPopupSheet(activity: MainActivity, session: GeckoSession, onClose: () -> Unit) {
    val view = remember { GeckoView(activity) }
    DisposableEffect(session) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var tries = 0
        lateinit var attach: Runnable
        attach = Runnable {
            if (session.isOpen) view.setSession(session) else if (tries++ < 60) handler.postDelayed(attach, 40)
        }
        handler.post(attach)
        onDispose {
            handler.removeCallbacks(attach)
            view.releaseSession()
            if (session.isOpen) session.close()
        }
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Neo.popover, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_shield), null, tint = LocalAccent.current.a1, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text("Scudo anti-pubblicità", color = Neo.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
        }
        Text("Il pulsante grande spegne o riaccende il blocco su questo sito.", color = Neo.text3, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp))
        AndroidView(factory = { view }, modifier = Modifier.fillMaxWidth().height(560.dp).padding(top = 8.dp))
    }
}

@Composable
fun SmallImage(res: Int, size: Int = 20) = Image(painterResource(res), null, modifier = Modifier.size(size.dp))
