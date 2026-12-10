package com.voxa.translator

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.*
import androidx.compose.ui.draw.alpha
import androidx.navigation.NavController

private data class Feature(val route: String, val title: String, val sub: String, val icon: ImageVector)

@Composable
fun HomeScreen(nav: NavController) {
    val items = listOf(
        Feature("text", "Text Translator", "Type & translate", Icons.Default.Translate),
        Feature("voice", "Voice Translator", "Speak & listen", Icons.Default.Mic),
        Feature("screen", "Screen Translator", "Translate what's on screen", Icons.Default.ScreenShare),
        Feature("floating", "Floating Translator", "Bubble over any app", Icons.Default.BubbleChart),
        Feature("history", "History", "Saved on this device", Icons.Default.History),
        Feature("settings", "Settings", "Languages, voice, privacy", Icons.Default.Settings),
    )
    val glow by rememberInfiniteTransition(label = "glow").animateFloat(
        .55f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g"
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Image(
            painterResource(R.drawable.voxa_logo), "VOXA Translator",
            Modifier.fillMaxWidth().aspectRatio(1.35f).clip(RoundedCornerShape(28.dp))
                .border(2.dp, NeonBrush, RoundedCornerShape(28.dp)).alpha(glow),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(18.dp))
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { f ->
                    Glass(Modifier.weight(1f).clickable { nav.navigate(f.route) }) {
                        Icon(f.icon, null, tint = Cyan, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(f.title, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(f.sub, color = Color(0xFFB8BEDB), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
