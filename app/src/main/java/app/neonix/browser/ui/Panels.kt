package app.neonix.browser.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.neonix.browser.Browser
import app.neonix.browser.BuildConfig
import app.neonix.browser.Downloads
import app.neonix.browser.ENGINES
import app.neonix.browser.MainActivity
import app.neonix.browser.NeonixApp
import app.neonix.browser.Overlay
import app.neonix.browser.R
import app.neonix.browser.Store
import app.neonix.browser.UiState
import app.neonix.browser.Updater
import app.neonix.browser.hostOf
import kotlinx.coroutines.launch
import org.mozilla.geckoview.StorageController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================== schede aperte

@Composable
fun TabSwitcher(browser: Browser, ui: UiState) {
    val accent = LocalAccent.current
    Box(Modifier.fillMaxSize().background(Neo.frame).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { ui.overlay = Overlay.NONE }) { Icon(Icons.Default.ArrowBack, "Indietro", tint = Neo.text) }
                Text("Schede aperte (${browser.tabs.size})", color = Neo.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { browser.closeAll(); ui.overlay = Overlay.NONE }) { Text("Chiudi tutte", color = Neo.danger) }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(browser.tabs, key = { it.id }) { t ->
                    val selected = t.id == browser.activeId
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(Neo.surface)
                            .then(if (selected) Modifier.border(2.dp, accent.horizontal, RoundedCornerShape(16.dp)) else Modifier)
                            .clickable { browser.select(t); ui.overlay = Overlay.NONE },
                    ) {
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (t.showNewTab) "Nuova scheda" else t.title, color = Neo.text, fontSize = 13.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            IconButton(onClick = { browser.close(t) }) { Icon(Icons.Default.Close, "Chiudi", tint = Neo.text2, modifier = Modifier.size(18.dp)) }
                        }
                        Box(Modifier.fillMaxWidth().aspectRatio(0.78f).background(Neo.bg), contentAlignment = Alignment.Center) {
                            val thumb = t.thumbnail
                            when {
                                thumb != null && !t.showNewTab -> Image(thumb.asImageBitmap(), null, contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
                                t.showNewTab -> Image(painterResource(R.drawable.ic_logo), null, modifier = Modifier.size(48.dp))
                                else -> Text(hostOf(t.url) ?: "", color = Neo.text3, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { browser.newTab(); ui.overlay = Overlay.NONE },
            containerColor = accent.a1, contentColor = Color(0xFF06060A),
            icon = { Icon(Icons.Default.Add, null) }, text = { Text("Nuova scheda", fontWeight = FontWeight.Bold) },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
        )
    }
}

// ============================================================== pannelli

@Composable
fun Panels(activity: MainActivity, browser: Browser, ui: UiState) {
    val title = when (ui.overlay) {
        Overlay.BOOKMARKS -> "Preferiti"
        Overlay.HISTORY -> "Cronologia"
        Overlay.DOWNLOADS -> "Download"
        Overlay.SETTINGS -> "Impostazioni"
        Overlay.CUSTOMIZE -> "Personalizza Nuova scheda"
        else -> ""
    }
    Column(Modifier.fillMaxSize().background(Neo.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(Neo.toolbar).padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { ui.overlay = Overlay.NONE }) { Icon(Icons.Default.ArrowBack, "Indietro", tint = Neo.text) }
            Text(title, color = Neo.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        val open = { url: String -> browser.active?.let { browser.load(it, url) } ?: browser.newTab(url); ui.overlay = Overlay.NONE }
        when (ui.overlay) {
            Overlay.BOOKMARKS -> BookmarksList(open)
            Overlay.HISTORY -> HistoryList(open)
            Overlay.DOWNLOADS -> DownloadsList(activity)
            Overlay.SETTINGS -> SettingsList(activity, browser, ui)
            Overlay.CUSTOMIZE -> CustomizeList()
            else -> {}
        }
    }
}

@Composable
private fun Empty(icon: Int, text: String) {
    Column(Modifier.fillMaxWidth().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(icon), null, tint = Neo.text3, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(10.dp))
        Text(text, color = Neo.text3, fontSize = 14.sp)
    }
}

@Composable
private fun ItemRow(icon: Int, title: String, sub: String, trailing: String? = null, onClick: () -> Unit, onDelete: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = Neo.text3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Neo.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = Neo.text3, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) Text(trailing, color = Neo.text3, fontSize = 12.sp)
        if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Default.Close, "Rimuovi", tint = Neo.text3, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun BookmarksList(open: (String) -> Unit) {
    if (Store.bookmarks.isEmpty()) { Empty(R.drawable.ic_star_outline, "Nessun preferito. Usa ★ nel menu ⋮."); return }
    LazyColumn {
        items(Store.bookmarks.toList(), key = { it.url }) { b ->
            ItemRow(R.drawable.ic_star, b.title, b.url, onClick = { open(b.url) }, onDelete = { Store.removeBookmark(b.url) })
        }
    }
}

@Composable
private fun HistoryList(open: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("d MMM · HH:mm", Locale.ITALIAN) }
    Column {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it }, placeholder = { Text("Cerca nella cronologia") }, singleLine = true, modifier = Modifier.weight(1f))
            IconButton(onClick = { Store.clearHistory() }) { Icon(Icons.Default.Delete, "Cancella cronologia", tint = Neo.danger) }
        }
        val q = query.lowercase()
        val list = Store.history.filter { q.isEmpty() || it.url.lowercase().contains(q) || it.title.lowercase().contains(q) }.take(500)
        if (list.isEmpty()) { Empty(R.drawable.ic_history, "Nessun risultato"); return }
        LazyColumn {
            items(list, key = { it.time.toString() + it.url }) { h ->
                ItemRow(R.drawable.ic_history, h.title, h.url, trailing = fmt.format(Date(h.time)), onClick = { open(h.url) }, onDelete = { Store.removeHistory(h) })
            }
        }
    }
}

@Composable
private fun DownloadsList(activity: MainActivity) {
    if (Store.downloads.isEmpty()) { Empty(R.drawable.ic_download, "Nessun download"); return }
    Column {
        TextButton(onClick = { Store.clearDownloads() }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Pulisci elenco") }
        LazyColumn {
            items(Store.downloads.toList(), key = { it.time.toString() + it.name }) { d ->
                val size = if (d.size > 1_048_576) "%.1f MB".format(d.size / 1_048_576f) else "${d.size / 1024} KB"
                ItemRow(R.drawable.ic_download, d.name, "$size · nella cartella Download", onClick = {
                    runCatching { Downloads.openFile(activity, d) }.onFailure { activity.toast("Nessuna app può aprire questo file") }
                })
            }
        }
    }
}

// ============================================================== impostazioni

@Composable
private fun Section(title: String) {
    Text(title.uppercase(), color = Neo.text3, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 6.dp))
}

@Composable
private fun SwitchRow(title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Neo.text, fontSize = 15.sp)
            if (sub != null) Text(sub, color = Neo.text3, fontSize = 12.sp)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = accent.a1, checkedThumbColor = Color.White))
    }
}

@Composable
private fun ActionRow(title: String, sub: String? = null, color: Color = Neo.text, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(title, color = color, fontSize = 15.sp)
        if (sub != null) Text(sub, color = Neo.text3, fontSize = 12.sp)
    }
}

@Composable
private fun AccentPicker() {
    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ACCENTS.forEach { (key, a) ->
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(a.brush)
                    .then(if (Store.accent == key) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                    .clickable { Store.accent = key; Store.saveSettings() },
            )
        }
    }
}

@Composable
private fun SettingsList(activity: MainActivity, browser: Browser, ui: UiState) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    LazyColumn {
        item {
            Section("Scudo anti-pubblicità")
            SwitchRow("Blocca pubblicità e tracker", "uBlock Origin integrato: pubblicità, popup, tracker, anche su YouTube", Store.shieldEnabled) {
                NeonixApp.instance.setShield(it)
                Store.saveSettings()
                browser.active?.let { t -> if (!t.showNewTab) t.session.reload() }
            }
            ActionRow("Impostazioni avanzate di uBlock", "Liste filtri (anche AdGuard), siti attendibili, regole personali") {
                val url = NeonixApp.instance.ublock?.metaData?.optionsPageUrl
                if (url != null) { browser.newTab(url); ui.overlay = Overlay.NONE } else activity.toast("Lo scudo si sta ancora avviando")
            }

            Section("Ricerca")
            ENGINES.forEach { (key, value) ->
                Row(Modifier.fillMaxWidth().clickable { Store.searchEngine = key; Store.saveSettings() }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(Store.searchEngine == key, { Store.searchEngine = key; Store.saveSettings() })
                    Text(value.first, color = Neo.text, fontSize = 15.sp)
                }
            }

            Section("Aspetto")
            Text("Colore neon", color = Neo.text, fontSize = 15.sp, modifier = Modifier.padding(start = 20.dp, top = 4.dp))
            AccentPicker()
            ActionRow("Personalizza Nuova scheda", "Sfondo, scorciatoie, elementi della pagina") { ui.overlay = Overlay.CUSTOMIZE }

            Section("Schede")
            SwitchRow("Riapri le schede all'avvio", null, Store.restoreTabs) { Store.restoreTabs = it; Store.saveSettings() }

            Section("Privacy")
            ActionRow("Cancella dati di navigazione", "Cookie, cache, accessi ai siti e cronologia", color = Neo.danger) {
                NeonixApp.instance.runtime.storageController.clearData(StorageController.ClearFlags.ALL)
                Store.clearHistory()
                activity.toast("Dati di navigazione cancellati")
            }

            Section("Aggiornamenti")
            val rel = ui.update
            ActionRow(
                if (rel != null) "Aggiorna a Neonix ${rel.version}" else "Controlla aggiornamenti",
                if (checking) "Controllo in corso…" else "Versione installata: ${BuildConfig.VERSION_NAME}",
                color = if (rel != null) LocalAccent.current.a1 else Neo.text,
            ) {
                if (rel != null) activity.installUpdate()
                else {
                    checking = true
                    scope.launch {
                        ui.update = Updater.check()
                        checking = false
                        if (ui.update == null) activity.toast("Hai già la versione più recente")
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ============================================================== personalizza Nuova scheda

private val NT_COLORS = listOf(0xFF0B0B12L, 0xFF101A2BL, 0xFF1A1026L, 0xFF0F1F1AL, 0xFF2A1212L, 0xFF1F1F1FL)

@Composable
private fun CustomizeList() {
    val accent = LocalAccent.current
    LazyColumn {
        item {
            Section("Sfondo")
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(accent.brush)
                        .then(if (Store.ntBackground == "neonix") Modifier.border(3.dp, Color.White, RoundedCornerShape(12.dp)) else Modifier)
                        .clickable { Store.ntBackground = "neonix"; Store.saveSettings() },
                    contentAlignment = Alignment.Center,
                ) { Text("Neonix", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                NT_COLORS.forEach { c ->
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(Color(c)).border(1.dp, Neo.surface3, CircleShape)
                            .then(if (Store.ntBackground == "color" && Store.ntColor == c) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                            .clickable { Store.ntBackground = "color"; Store.ntColor = c; Store.saveSettings() }
                            .align(Alignment.CenterVertically),
                    )
                }
            }

            Section("Scorciatoie")
            Row(Modifier.fillMaxWidth().clickable { Store.ntTopSites = false; Store.saveSettings() }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(!Store.ntTopSites, { Store.ntTopSites = false; Store.saveSettings() })
                Column { Text("Le mie scorciatoie", color = Neo.text, fontSize = 15.sp); Text("Aggiungi con + e tieni premuto per modificare", color = Neo.text3, fontSize = 12.sp) }
            }
            Row(Modifier.fillMaxWidth().clickable { Store.ntTopSites = true; Store.saveSettings() }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(Store.ntTopSites, { Store.ntTopSites = true; Store.saveSettings() })
                Column { Text("Siti più visitati", color = Neo.text, fontSize = 15.sp); Text("Scelti in automatico dalla cronologia", color = Neo.text3, fontSize = 12.sp) }
            }
            SwitchRow("Mostra scorciatoie", null, Store.ntShowShortcuts) { Store.ntShowShortcuts = it; Store.saveSettings() }
            ActionRow("Ripristina scorciatoie predefinite") { Store.resetShortcuts() }

            Section("Elementi della pagina")
            SwitchRow("Logo Neonix", null, Store.ntShowLogo) { Store.ntShowLogo = it; Store.saveSettings() }
            SwitchRow("Data e ora", null, Store.ntShowClock) { Store.ntShowClock = it; Store.saveSettings() }

            Section("Colore neon")
            AccentPicker()
            Spacer(Modifier.height(32.dp))
        }
    }
}
