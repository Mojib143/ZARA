package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.ZaraAppContainer
import com.example.data.preferences.AppPreferences
import com.example.localization.LocalZaraStrings
import com.example.localization.stringsFor
import com.example.ui.navigation.ZaraNavigationRoot
import com.example.ui.theme.ZaraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = ZaraAppContainer(applicationContext)
        setContent {
            val prefs by remember(container) { container.preferencesRepository.preferencesFlow }
                .collectAsStateWithLifecycle(initialValue = AppPreferences())
            val localizedStrings = remember(prefs.language) { stringsFor(prefs.language) }

            CompositionLocalProvider(LocalZaraStrings provides localizedStrings) {
                ZaraTheme(themeMode = prefs.themeMode) {
                    ZaraNavigationRoot(
                        container = container,
                        prefs = prefs
                    )
                }
            }
        }
    }
}
