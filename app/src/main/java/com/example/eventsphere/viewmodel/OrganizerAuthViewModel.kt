package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.OrganizerRepository
import com.eventsphere.app.model.UserRole
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.launch

/** Sign-in and sign-up for the Organizer portal (the only organizer auth ViewModel). */
class OrganizerAuthViewModel : ViewModel() {

    private val repo = OrganizerRepository()
    private val authManager = FirebaseAuthManager()

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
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
                // Rejects (and signs back out) any account that isn't an organizer.
                authManager.loginAs(email.trim(), password, UserRole.ORGANIZER)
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

    fun register(name: String, email: String, clubName: String, teacherCode: String, password: String, onDone: () -> Unit) {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val cleanClub = clubName.trim()
        val cleanCode = teacherCode.trim()

        errorMessage = when {
            cleanName.isBlank() || cleanEmail.isBlank() || cleanClub.isBlank() || password.isBlank() ->
                "Please fill in all fields"
            cleanCode.isBlank() -> "Teacher Code is required"
            !EMAIL_REGEX.matches(cleanEmail) -> "Enter a valid email address"
            password.length < 6 -> "Password must be at least 6 characters"
            else -> null
        }
        if (errorMessage != null || isLoading) return

        viewModelScope.launch {
            isLoading = true
            try {
                val user = authManager.registerWithEmail(cleanEmail, password)
                try {
                    repo.createOrganizerProfile(user.uid, cleanName, cleanEmail, cleanClub, cleanCode)
                } catch (e: Exception) {
                    // users/{uid}.role is what makes this an organizer account; without
                    // it the email would be taken by an account no portal accepts.
                    authManager.discardNewAccount(user)
                    throw IllegalStateException(
                        "Couldn't save your organizer profile. " +
                            e.userMessage("Please try again."),
                        e
                    )
                }
                onDone()
            } catch (e: FirebaseAuthUserCollisionException) {
                errorMessage = "An account with this email already exists"
            } catch (e: FirebaseAuthWeakPasswordException) {
                errorMessage = e.reason ?: "Please choose a stronger password"
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                errorMessage = "Enter a valid email address"
            } catch (e: FirebaseNetworkException) {
                errorMessage = "No connection. Check your network and try again."
            } catch (e: Exception) {
                errorMessage = e.userMessage("Registration failed")
            } finally {
                isLoading = false
            }
        }
    }

    private companion object {
        // Same check StudentAuthViewModel uses.
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
