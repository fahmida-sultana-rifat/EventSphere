package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.model.UserRole
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.launch

/** Sign-in for the single Teacher/Admin portal. There is no separate Teacher or Admin login. */
class TeacherAuthViewModel : ViewModel() {

    private val authManager = FirebaseAuthManager()

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var resetMessage by mutableStateOf<String?>(null)
        private set

    /** Whether [resetMessage] reports success, so the screen colors it green, not red. */
    var resetSucceeded by mutableStateOf(false)
        private set

    fun login(email: String, password: String, onDone: () -> Unit) {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please enter your email and password"
            return
        }
        if (isLoading) return

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                // Rejects (and signs back out) any account without the Teacher/Admin role.
                authManager.loginAs(email.trim(), password, UserRole.TEACHER_ADMIN)
                onDone()
            } catch (e: FirebaseAuthInvalidUserException) {
                errorMessage = "No account found with this email"
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                errorMessage = "Incorrect email or password"
            } catch (e: FirebaseNetworkException) {
                errorMessage = "No connection. Check your network and try again."
            } catch (e: Exception) {
                errorMessage = e.userMessage("Login failed")
            } finally {
                isLoading = false
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            resetSucceeded = false
            resetMessage = "Please enter your email first"
            return
        }
        authManager.sendPasswordReset(email.trim()) { success, error ->
            resetSucceeded = success
            resetMessage = if (success) "Password reset email sent!" else error ?: "Unable to send reset email"
        }
    }

    fun clearError() {
        errorMessage = null
        resetMessage = null
        resetSucceeded = false
    }
}
