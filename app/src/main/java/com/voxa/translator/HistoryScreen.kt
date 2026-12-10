package com.voxa.translator

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen() {
    val ctx = LocalContext.current
    val dao = remember { Db.get(ctx).dao() }
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val list by remember(q) { dao.search(q.trim()) }.collectAsState(emptyList())

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("History", style = MaterialTheme.typography.headlineSmall, color = Cyan, modifier = Modifier.weight(1f))
            TextButton({ confirm = true }, enabled = list.isNotEmpty()) { Icon(Icons.Default.DeleteForever, null); Spacer(Modifier.width(4.dp)); Text("Clear all") }
        }
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true,
            placeholder = { Text("Search history") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        if (list.isEmpty()) Text(if (q.isBlank()) "No translations saved yet." else "No matches.", color = Color(0xFFB8BEDB), modifier = Modifier.padding(top = 24.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { h ->
                Glass(Modifier.fillMaxWidth()) {
                    Text("${Langs.name(h.src)} → ${Langs.name(h.tgt)} • ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(h.time))}",
                        color = Cyan, style = MaterialTheme.typography.labelSmall)
                    Text(h.input, color = Color(0xFFB8BEDB))
                    Spacer(Modifier.height(4.dp))
                    Text(h.output, color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Row {
                        IconButton({ copyText(ctx, h.output) }) { Icon(Icons.Default.ContentCopy, "Copy", tint = Cyan) }
                        IconButton({ shareText(ctx, "${h.input}\n${h.output}") }) { Icon(Icons.Default.Share, "Share", tint = Cyan) }
                        IconButton({ scope.launch { dao.delete(h.id) } }) { Icon(Icons.Default.Delete, "Delete", tint = Purple) }
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete all history?") }, text = { Text("This permanently removes every saved translation from this device.") },
        confirmButton = { TextButton({ scope.launch { dao.clear() }; confirm = false }) { Text("Delete all") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } }
    )
}
