package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.PgVisitorTheme

class MainActivity : ComponentActivity() {

    private var openVisitorFromDeepLink by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openVisitorFromDeepLink = isVisitorDeepLink(intent)
        setContent {
            PgVisitorTheme {
                AppNavigation(openVisitorFromDeepLink = openVisitorFromDeepLink)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isVisitorDeepLink(intent)) {
            openVisitorFromDeepLink = true
        }
    }

    private fun isVisitorDeepLink(intent: Intent?): Boolean {
        val data = intent?.data ?: return false
        if (data.scheme == "pgvisitor" && data.host == "register") return true
        val host = data.host?.lowercase() ?: return false
        return data.scheme == "https" && (
            host == com.example.domain.PgQrConfig.CANONICAL_HOST ||
                host == com.example.domain.PgQrConfig.CANONICAL_ALT_HOST
            )
    }
}
