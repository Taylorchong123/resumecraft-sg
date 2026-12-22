package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.app.ResumeAppContainer
import com.example.data.local.AppPreferences
import com.example.ui.navigation.ResumeCraftApp
import com.example.ui.theme.ResumeCraftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val container = ResumeAppContainer(applicationContext)

        setContent {
            val prefs by container.settingsDataStore.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

            ResumeCraftTheme(themeMode = prefs.themeMode) {
                ResumeCraftApp(container = container)
            }
        }
    }
}
