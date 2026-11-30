package com.lingualive.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted && Settings.canDrawOverlays(this)) startLiveService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(color = Color(0xFF101319), modifier = Modifier.fillMaxSize()) {
                    var overlayEnabled by remember { mutableStateOf(Settings.canDrawOverlays(this@MainActivity)) }
                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text("LinguaLive", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                        Text("Chinese speech → English subtitles", color = Color(0xFFB7C2CB))
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2228)), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Live translation prototype", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("This phase listens through your phone microphone, recognizes Mandarin speech and translates it into English. It does not yet capture TikTok's internal audio directly.", color = Color(0xFFD8E0E5))
                            }
                        }
                        Text("Step 1 · Allow floating subtitles", color = Color(0xFF6EE7C8), style = MaterialTheme.typography.titleMedium)
                        Button(onClick = {
                            if (!Settings.canDrawOverlays(this@MainActivity)) {
                                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                            }
                            overlayEnabled = Settings.canDrawOverlays(this@MainActivity)
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (overlayEnabled) "Overlay permission enabled" else "Grant overlay permission")
                        }
                        Button(onClick = {
                            overlayEnabled = Settings.canDrawOverlays(this@MainActivity)
                            if (!overlayEnabled) {
                                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                            } else if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                startLiveService()
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("Start microphone translation")
                        }
                        Button(onClick = { stopService(Intent(this@MainActivity, SubtitleOverlayService::class.java)) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Stop translation")
                        }
                        Text("Status: ${if (overlayEnabled) "Overlay permission enabled" else "Overlay permission needed"}", color = Color(0xFFB7C2CB))
                        Spacer(Modifier.weight(1f))
                        Text("Recognition speed and accuracy depend on your phone's speech service, microphone sound and internet connection. Keep TikTok playing aloud near the phone.", color = Color(0xFF8D9AA5), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    private fun startLiveService() {
        ContextCompat.startForegroundService(this, Intent(this, SubtitleOverlayService::class.java))
    }
}
