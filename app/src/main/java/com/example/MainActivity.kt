package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.AppNavigation
import com.example.ui.theme.RendaFixaTheme
import com.google.android.gms.ads.MobileAds

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching { MobileAds.initialize(this) {} }
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkThemeOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
            val activeDark = darkThemeOverride ?: systemDark

            RendaFixaTheme(darkTheme = activeDark) {
                AppNavigation(
                    isDarkTheme = activeDark,
                    onToggleTheme = { darkThemeOverride = !activeDark }
                )
            }
        }
    }
}
