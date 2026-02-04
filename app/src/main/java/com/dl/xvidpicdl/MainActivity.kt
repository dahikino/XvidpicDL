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

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val sharedUrl = handleSharedIntent(intent)

        setContent {
            XvidpicDLTheme {
                var showSettings by remember { mutableStateOf(false) }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (showSettings) {
                        SettingsScreen(
                            onNavigateBack = { showSettings = false }
                        )
                    } else {
                        MainScreen(
                            sharedUrl = sharedUrl,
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
            // Re-create content with new URL
            setContent {
                XvidpicDLTheme {
                    var showSettings by remember { mutableStateOf(false) }

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        if (showSettings) {
                            SettingsScreen(
                                onNavigateBack = { showSettings = false }
                            )
                        } else {
                            MainScreen(
                                sharedUrl = url,
                                onNavigateToSettings = { showSettings = true }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun handleSharedIntent(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            return intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                // Extract URL from shared text
                extractUrl(text)
            }
        }
        return null
    }

    private fun extractUrl(text: String): String? {
        // Pattern pour Twitter/X, TikTok et YouTube
        val urlPattern = Regex(
            "(https?://)?(www\\.)?(twitter\\.com|x\\.com|mobile\\.twitter\\.com|mobile\\.x\\.com|" +
            "tiktok\\.com|vm\\.tiktok\\.com|vt\\.tiktok\\.com|" +
            "youtube\\.com|youtu\\.be|m\\.youtube\\.com)/[^\\s]+"
        )
        return urlPattern.find(text)?.value?.let { url ->
            if (!url.startsWith("http")) "https://$url" else url
        }
    }
}
