package com.quietpulse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.quietpulse.service.NotificationPoster
import com.quietpulse.ui.navigation.QuietPulseNavHost
import com.quietpulse.ui.theme.QuietPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialTab = intent?.getStringExtra(NotificationPoster.EXTRA_NAV_TAB)

        setContent {
            QuietPulseTheme(darkTheme = true, dynamicColor = true) {
                QuietPulseNavHost(initialTab = initialTab)
            }
        }
    }
}
