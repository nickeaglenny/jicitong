package com.metrocommute.passadvisor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.metrocommute.passadvisor.ui.JiciTongApp
import com.metrocommute.passadvisor.ui.theme.JiciTongTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JiciTongTheme {
                JiciTongApp()
            }
        }
    }
}