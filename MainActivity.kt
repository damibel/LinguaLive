package com.lingualive.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(color = Color(0xFF101319), modifier = Modifier.fillMaxSize()) {
                    var overlayEnabled by remember { mutableStateOf(Settings.canDrawOverlays(this@MainActivity)) }
                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text("LinguaLive", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                        Text("Live Chinese → English subtitles", color = Color(0xFFB7C2CB))
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2228)), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Prototype", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("This starter version previews a floating subtitle panel. Live speech recognition and translation will be connected next.", color = Color(0xFFD8E0E5))
                            }
                        }
                        Text("Step 1 · Allow floating subtitles", color = Color(0xFF6EE7C8), style = MaterialTheme.typography.titleMedium)
                        Button(onClick = {
                            if (!Settings.canDrawOverlays(this@MainActivity)) {
                                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                            } else overlayEnabled = true
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (overlayEnabled) "Overlay permission enabled" else "Grant overlay permission")
                        }
                        Button(onClick = {
                            overlayEnabled = Settings.canDrawOverlays(this@MainActivity)
                            if (overlayEnabled) startService(Intent(this@MainActivity, SubtitleOverlayService::class.java))
                        }, modifier = Modifier.fillMaxWidth(), enabled = overlayEnabled) {
                            Text("Show subtitle demo")
                        }
                        Text("Status: ${if (overlayEnabled) "Ready for demo" else "Permission needed"}", color = Color(0xFFB7C2CB))
                        Spacer(Modifier.weight(1f))
                        Text("Next build: capture TikTok audio → streaming Chinese speech recognition → English translation → update subtitles.", color = Color(0xFF8D9AA5), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
