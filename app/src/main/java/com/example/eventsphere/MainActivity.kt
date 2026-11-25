package com.example.eventsphere

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.navigation.AppNavigation
import com.eventsphere.app.ui.theme.EventSphereTheme
import com.eventsphere.app.ui.theme.ThemeMode
import com.eventsphere.app.ui.theme.ThemePreferenceManager
import com.eventsphere.app.ui.theme.ThemeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Firebase is initialized once, before this runs, by FirebaseInitProvider (merged
        // into the manifest by firebase-common) from app/google-services.json.

        val preferenceManager = ThemePreferenceManager(this)

        setContent {
            val themeViewModel: ThemeViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                        @Suppress("UNCHECKED_CAST")
                        return ThemeViewModel(preferenceManager) as T
                    }
                }
            )

            EventSphereTheme(darkTheme = themeViewModel.themeMode == ThemeMode.DARK) {
                // The portals' background rather than Material's default surface, which
                // showed as a lavender flash on the startup and role-check spinners. The
                // content color is set too: Material can't derive one for a non-theme
                // color and would fall back to black text in dark mode.
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = EventSphereTheme.colors.background,
                    contentColor = EventSphereTheme.colors.textPrimary
                ) {
                    AppNavigation(themeViewModel = themeViewModel)
                }
            }
        }
    }
}
