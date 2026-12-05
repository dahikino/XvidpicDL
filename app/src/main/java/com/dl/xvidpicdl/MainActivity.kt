package com.dl.xvidpicdl

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.dl.xvidpicdl.ui.MainScreen
import com.dl.xvidpicdl.ui.SettingsScreen
import com.dl.xvidpicdl.ui.theme.XvidpicDLTheme
import com.dl.xvidpicdl.util.PlatformDetector

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedUrl = handleSharedIntent(intent)
        val isFromShare = sharedUrl != null

        setContent {
            XvidpicDLTheme {
                var showSettings by remember { mutableStateOf(false) }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (showSettings) {
                        SettingsScreen(onNavigateBack = { showSettings = false })
                    } else {
                        MainScreen(
                            sharedUrl = sharedUrl,
                            autoDownload = isFromShare,
                            onNavigateToSettings = { showSettings = true }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Handle new shared URLs when app is already running
        handleSharedIntent(intent)?.let { url ->
            setContent {
                XvidpicDLTheme {
                    var showSettings by remember { mutableStateOf(false) }
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        if (showSettings) {
                            SettingsScreen(onNavigateBack = { showSettings = false })
                        } else {
                            MainScreen(
                                sharedUrl = url,
                                autoDownload = true,
                                onNavigateToSettings = { showSettings = true }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun handleSharedIntent(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            return intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                val extracted = PlatformDetector.extractUrlFromText(text)
                if (PlatformDetector.detectPlatform(extracted) != PlatformDetector.Platform.UNKNOWN ||
                    PlatformDetector.isShortenerUrl(extracted)
                ) {
                    extracted
                } else {
                    null
                }
            }
        }
        return null
    }
}
