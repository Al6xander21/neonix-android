package app.neonix.browser.ui

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.neonix.browser.Browser
import app.neonix.browser.BrowserTab
import app.neonix.browser.IconLoader
import app.neonix.browser.Overlay
import app.neonix.browser.R
import app.neonix.browser.Shortcut
import app.neonix.browser.Store
import app.neonix.browser.UiState
import app.neonix.browser.engineName
import app.neonix.browser.hostOf
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalTextApi::class)
@Composable
fun NewTabPage(browser: Browser, tab: BrowserTab, ui: UiState, onSearchClick: () -> Unit) {
    val accent = LocalAccent.current
    var editIndex by remember { mutableStateOf<Int?>(null) } // -1 = nuova scorciatoia
    val background = if (Store.ntBackground == "color") Modifier.background(Color(Store.ntColor))
    else Modifier.background(Neo.bg).background(
        Brush.radialGradient(listOf(accent.a1.copy(alpha = .22f), Color.Transparent), radius = 900f, center = androidx.compose.ui.geometry.Offset(0f, 0f)),
    ).background(
        Brush.radialGradient(listOf(accent.a2.copy(alpha = .18f), Color.Transparent), radius = 900f, center = androidx.compose.ui.geometry.Offset(1400f, 200f)),
    )

    Box(Modifier.fillMaxSize().then(background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            if (Store.ntShowClock) Clock()
            if (Store.ntShowLogo) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_logo), null, modifier = Modifier.size(46.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("NEONIX", style = TextStyle(brush = accent.horizontal, fontFamily = Orbitron, fontWeight = FontWeight.Black, fontSize = 34.sp, letterSpacing = 4.sp))
                }
            }
            Spacer(Modifier.height(26.dp))
            // Campo di ricerca (apre la barra degli indirizzi)
            Row(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(Neo.surface)
                    .clickable(onClick = onSearchClick).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = Neo.text3, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text("Cerca con ${engineName()} o digita un URL", color = Neo.text3, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(26.dp))

            if (Store.ntShowShortcuts) {
                val list: List<Shortcut> = if (Store.ntTopSites) Store.topSites(8) else Store.shortcuts.toList()
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    maxItemsInEachRow = 4,
                ) {
                    list.take(12).forEachIndexed { i, sc ->
                        ShortcutTile(sc, editable = !Store.ntTopSites,
                            onOpen = { browser.load(tab, sc.url) },
                            onEdit = { editIndex = i },
                            onRemove = {
                                Store.shortcuts.removeAt(i)
                                Store.saveShortcuts()
                            })
                    }
                    if (!Store.ntTopSites && list.size < 12) AddTile { editIndex = -1 }
                }
            }
            Spacer(Modifier.height(28.dp))
            Row(
                Modifier.clip(RoundedCornerShape(18.dp)).background(Neo.surface.copy(alpha = .85f))
                    .clickable { ui.overlay = Overlay.CUSTOMIZE }.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_palette), null, tint = Neo.text2, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Personalizza", color = Neo.text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    editIndex?.let { idx ->
        ShortcutDialog(existing = Store.shortcuts.getOrNull(idx), onDismiss = { editIndex = null }) { sc ->
            if (idx >= 0 && idx < Store.shortcuts.size) Store.shortcuts[idx] = sc else Store.shortcuts.add(sc)
            Store.saveShortcuts()
            editIndex = null
        }
    }
}

@Composable
private fun Clock() {
    val text by produceState(initialValue = now()) {
        while (true) { delay(15_000); value = now() }
    }
    Text(text, color = Neo.text2, fontSize = 13.sp, letterSpacing = 1.sp)
}

private fun now(): String =
    SimpleDateFormat("EEEE d MMMM · HH:mm", Locale.ITALIAN).format(Date()).replaceFirstChar { it.uppercase() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTile(sc: Shortcut, editable: Boolean, onOpen: () -> Unit, onEdit: () -> Unit, onRemove: () -> Unit) {
    val accent = LocalAccent.current
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val icon by produceState<Bitmap?>(initialValue = null, sc.url) { value = IconLoader.load(ctx, sc.url) }
    Box {
        Column(
            Modifier.width(80.dp).clip(RoundedCornerShape(14.dp))
                .combinedClickable(onClick = onOpen, onLongClick = { menu = true })
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(Neo.surface), contentAlignment = Alignment.Center) {
                val bmp = icon
                if (bmp != null) {
                    Image(bmp.asImageBitmap(), sc.title, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
                } else {
                    Text(
                        (sc.title.ifBlank { hostOf(sc.url) ?: "?" }).take(1).uppercase(),
                        style = TextStyle(brush = accent.brush, fontWeight = FontWeight.Black, fontSize = 20.sp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(sc.title, color = Neo.text2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Neo.popover) {
            if (editable) {
                DropdownMenuItem(text = { Text("Modifica scorciatoia") }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text("Rimuovi", color = Neo.danger) }, onClick = { menu = false; onRemove() })
            } else {
                DropdownMenuItem(text = { Text("Apri") }, onClick = { menu = false; onOpen() })
            }
        }
    }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    Column(
        Modifier.width(80.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(54.dp).clip(CircleShape).border(1.5.dp, Neo.surface3, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, "Aggiungi", tint = Neo.text2)
        }
        Spacer(Modifier.height(8.dp))
        Text("Aggiungi", color = Neo.text2, fontSize = 12.sp)
    }
}

@Composable
private fun ShortcutDialog(existing: Shortcut?, onDismiss: () -> Unit, onSave: (Shortcut) -> Unit) {
    var name by remember { mutableStateOf(existing?.title ?: "") }
    var url by remember { mutableStateOf(existing?.url ?: "") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neo.popover,
        title = { Text(if (existing == null) "Aggiungi scorciatoia" else "Modifica scorciatoia") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(url, { url = it; error = "" }, label = { Text("URL") }, placeholder = { Text("es. youtube.com") }, singleLine = true)
                if (error.isNotEmpty()) Text(error, color = Neo.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val t = url.trim()
                val full = if (Regex("^[a-z]+://", RegexOption.IGNORE_CASE).containsMatchIn(t)) t else "https://$t"
                if (hostOf(full)?.contains('.') != true) { error = "Inserisci un indirizzo valido, es. youtube.com"; return@TextButton }
                onSave(Shortcut(name.trim().ifBlank { hostOf(full) ?: full }, full))
            }) { Text("Fine") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
