package com.eventsphere.app.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.FirestoreManager
import kotlinx.coroutines.launch

enum class ThemeMode { LIGHT, DARK }

/**
 * Persists the student's theme choice locally so the app opens in the right
 * theme instantly on next launch, with no network wait.
 */
class ThemePreferenceManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("eventsphere_prefs", Context.MODE_PRIVATE)

    fun getSavedTheme(): ThemeMode {
        val saved = prefs.getString(KEY_THEME, ThemeMode.DARK.name)
        return runCatching { ThemeMode.valueOf(saved ?: ThemeMode.DARK.name) }.getOrDefault(ThemeMode.DARK)
    }

    fun saveTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
    }
}

/**
 * Holds the current theme selection for the whole app. Created once in
 * MainActivity and read by every screen through EventSphereTheme / LocalAppColors.
 *
 * The choice is applied instantly from local SharedPreferences (so there's never
 * a flash of the wrong theme), then reconciled with the student's Firestore
 * profile (students/{uid}.themePreference) once they're known to be logged in,
 * so the same student sees their preferred theme on a different device too.
 */
class ThemeViewModel(
    private val preferenceManager: ThemePreferenceManager,
    private val authManager: FirebaseAuthManager = FirebaseAuthManager(),
    private val firestoreManager: FirestoreManager = FirestoreManager()
) : ViewModel() {

    var themeMode by mutableStateOf(preferenceManager.getSavedTheme())
        private set

    /** Call once after login/registration succeeds, or on app start if already logged in. */
    fun syncThemeForCurrentUser() {
        val uid = authManager.currentUser?.uid ?: return
        val modeAtStart = themeMode
        viewModelScope.launch {
            // The locally stored theme is already applied and correct enough. If
            // Firestore is unreachable this must stay a silent no-op — an unhandled
            // exception here would escape viewModelScope and crash the app on launch,
            // over nothing more than a colour scheme.
            val student = runCatching { firestoreManager.getStudentProfile(uid) }.getOrNull() ?: return@launch
            // The student switched theme while this was loading: their choice is newer
            // than the stored one, which used to overwrite it.
            if (themeMode != modeAtStart) return@launch
            val remoteMode = if (student.themePreference == "dark") ThemeMode.DARK else ThemeMode.LIGHT
            if (remoteMode != themeMode) {
                themeMode = remoteMode
                preferenceManager.saveTheme(remoteMode)
            }
        }
    }

    fun setTheme(mode: ThemeMode) {
        if (mode == themeMode) return
        // Applied and persisted locally first, so the switch is instant and survives
        // a restart even when the Firestore sync below fails.
        themeMode = mode
        preferenceManager.saveTheme(mode)

        val uid = authManager.currentUser?.uid ?: return
        viewModelScope.launch {
            runCatching {
                firestoreManager.updateThemePreference(uid, if (mode == ThemeMode.DARK) "dark" else "light")
            }
        }
    }
}
