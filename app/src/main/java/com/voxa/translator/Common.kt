package com.voxa.translator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch

fun copyText(c: Context, text: String) {
    (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("VOXA", text))
    Toast.makeText(c, "Copied", Toast.LENGTH_SHORT).show()
}

fun shareText(c: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    c.startActivity(Intent.createChooser(i, "Share translation").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Increments each time the screen resumes, so permission status can be re-read. */
@Composable
fun resumeTick(): Int {
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    return tick
}

@Composable
fun Glass(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface)
            .border(1.dp, NeonBorder, RoundedCornerShape(22.dp)).padding(16.dp),
        content = content
    )
}

@Composable
fun NeonButton(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(if (enabled) NeonBrush else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.Gray, Color.DarkGray)))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 22.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White); Spacer(Modifier.width(8.dp)) }
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SectionTitle(t: String) = Text(t, color = Cyan, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))

@Composable
fun LangBar(source: String, target: String, allowAuto: Boolean, onSource: (String) -> Unit, onTarget: (String) -> Unit, onSwap: () -> Unit) {
    var pick by remember { mutableStateOf(0) } // 1 source, 2 target
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            { pick = 1 }, Modifier.weight(1f), border = BorderStroke(1.dp, NeonBorder)
        ) { Text(Langs.name(source), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        IconButton(onSwap, enabled = source != Langs.AUTO) { Icon(Icons.Default.SwapHoriz, "Swap languages", tint = Cyan) }
        OutlinedButton(
            { pick = 2 }, Modifier.weight(1f), border = BorderStroke(1.dp, NeonBorder)
        ) { Text(Langs.name(target), maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
    if (pick != 0) LanguagePicker(
        includeAuto = pick == 1 && allowAuto,
        onPick = { if (pick == 1) onSource(it) else onTarget(it); pick = 0 },
        onDismiss = { pick = 0 }
    )
}

@Composable
fun LanguagePicker(includeAuto: Boolean, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var downloaded by remember { mutableStateOf(setOf("en")) }
    var busy by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(Unit) { runCatching { downloaded = Engine.downloaded() } }
    val list = Langs.all.filter { it.name.contains(query, true) || it.code.equals(query, true) }

    fun mutate(code: String, del: Boolean) {
        busy = busy + code
        scope.launch {
            try {
                if (del) Engine.delete(code) else Engine.download(code)
                downloaded = Engine.downloaded()
            } catch (e: Exception) {
                Toast.makeText(ctx, "Model ${if (del) "removal" else "download"} failed. Check your connection.", Toast.LENGTH_LONG).show()
            }
            busy = busy - code
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(26.dp), color = CardBg, modifier = Modifier.border(1.dp, NeonBorder, RoundedCornerShape(26.dp))) {
            Column(Modifier.padding(16.dp).heightIn(max = 560.dp)) {
                Text("Select language", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Offline model: tap the cloud to download or remove", color = Color(0xFFB8BEDB), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true,
                    placeholder = { Text("Search") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                LazyColumn {
                    if (includeAuto) item {
                        Text("Detect language", color = Cyan, modifier = Modifier.fillMaxWidth().clickable { onPick(Langs.AUTO) }.padding(vertical = 14.dp))
                    }
                    items(list, key = { it.code }) { l ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(l.code) }, verticalAlignment = Alignment.CenterVertically) {
                            Text(l.name, color = Color.White, modifier = Modifier.weight(1f).padding(vertical = 14.dp))
                            when {
                                l.code in busy -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                                l.code == "en" -> Icon(Icons.Default.CheckCircle, "Built in", tint = Cyan)
                                l.code in downloaded -> {
                                    Icon(Icons.Default.CheckCircle, "Downloaded", tint = Cyan)
                                    IconButton({ mutate(l.code, true) }) { Icon(Icons.Default.DeleteOutline, "Remove model", tint = Color(0xFFB8BEDB)) }
                                }
                                else -> IconButton({ mutate(l.code, false) }) { Icon(Icons.Default.CloudDownload, "Download model", tint = Purple) }
                            }
                        }
                    }
                }
            }
        }
    }
}
