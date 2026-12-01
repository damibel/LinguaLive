package com.lingualive.app

import android.content.Intent
import android.media.projection.MediaProjectionManager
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

    private val screenCaptureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {
                val serviceIntent = Intent(this, ScreenSubtitleService::class.java).apply {
                    putExtra(ScreenSubtitleService.EXTRA_RESULT_CODE, result.resultCode)
                    putExtra(ScreenSubtitleService.EXTRA_RESULT_DATA, result.data)
                }
                ContextCompat.startForegroundService(this, serviceIntent)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(color = Color(0xFF101319), modifier = Modifier.fillMaxSize()) {
                    var overlayEnabled by remember { mutableStateOf(Settings.canDrawOverlays(this@MainActivity)) }
                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("LinguaLive", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                        Text("Translate speech and subtitles into English", color = Color(0xFFB7C2CB))
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2228)), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Screen subtitle translation", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("Reads visible subtitles with OCR, identifies their language and translates them into English. This mode needs screen-capture permission.", color = Color(0xFFD8E0E5))
                                Button(onClick = {
                                    overlayEnabled = Settings.canDrawOverlays(this@MainActivity)
                                    if (!overlayEnabled) {
                                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                                    } else {
                                        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        screenCaptureLauncher.launch(manager.createScreenCaptureIntent())
                                    }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Start screen subtitle translation")
                                }
                                Button(onClick = {
                                    stopService(Intent(this@MainActivity, ScreenSubtitleService::class.java))
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Stop screen translation")
                                }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2228)), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Voice translation", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text("Microphone mode listens for Mandarin speech and translates it to English. It does not capture TikTok's internal audio.", color = Color(0xFFD8E0E5))
                                Button(onClick = {
                                    overlayEnabled = Settings.canDrawOverlays(this@MainActivity)
                                    if (!overlayEnabled) {
                                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                                    } else if (androidx.core.content.ContextCompat.checkSelfPermission(this@MainActivity, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                        startLiveService()
                                    } else {
                                        audioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                    }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Start microphone translation")
                                }
                                Button(onClick = {
                                    stopService(Intent(this@MainActivity, SubtitleOverlayService::class.java))
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Stop microphone translation")
                                }
                            }
                        }
                        Text("Screen translation currently scans visible text about once per second. OCR and translation support depend on installed ML models and the text's language/script; screen capture may be blocked by some apps.", color = Color(0xFF8D9AA5), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    private fun startLiveService() {
        ContextCompat.startForegroundService(this, Intent(this, SubtitleOverlayService::class.java))
    }
}
