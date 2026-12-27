package com.bd2germany.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.bd2germany.app.navigation.AppNavGraph
import com.bd2germany.app.ui.theme.BD2GermanyTheme
import com.bd2germany.app.ui.update.UpdateDialog

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Every page starts with a navy header, so the clock and battery are always white.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            BD2GermanyTheme {
                AppNavGraph()
                // New-version prompt from GitHub Releases, shown over any screen.
                UpdateDialog()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as BD2GermanyApplication).accountSync.onForeground()
    }
}
