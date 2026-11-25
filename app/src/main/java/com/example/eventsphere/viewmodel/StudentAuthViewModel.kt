package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.FirestoreManager
import com.eventsphere.app.model.Student
import com.eventsphere.app.model.UserRole
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.launch

/**
 * Shared ViewModel for both StudentLoginScreen and StudentRegistrationScreen.
 * Keeps Firebase logic out of Composables so the UI stays simple and testable.
 */
class StudentAuthViewModel @JvmOverloads constructor(
    private val authManager: FirebaseAuthManager = FirebaseAuthManager(),
    private val firestoreManager: FirestoreManager = FirestoreManager()
) : ViewModel() {

    var isLoading = mutableStateOf(false)
        private set

    var errorMessage = mutableStateOf<String?>(null)
        private set

    var resetStatusMessage = mutableStateOf<String?>(null)
        private set

    /** True when the last reset attempt succeeded, so the UI can colour it as success. */
    var resetSucceeded = mutableStateOf(false)
        private set

    var isSendingReset = mutableStateOf(false)
        private set

    /** Attempts student login. universityId is looked up to resolve the account's email,
     *  but since Firebase Auth requires an email, this MVP asks for email directly at
     *  login while University ID is captured at registration and stored in Firestore. */
    fun loginStudent(
        universityIdOrEmail: String,
        password: String,
        onSuccess: () -> Unit
    ) {
        errorMessage.value = null

        val identifier = universityIdOrEmail.trim()
        if (identifier.isBlank() || password.isBlank()) {
            errorMessage.value = "Please fill in all fields."
            return
        }
        if (!isValidEmail(identifier)) {
            errorMessage.value = "Enter your university email address (e.g. you@university.edu)."
            return
        }
        if (isLoading.value) return

        viewModelScope.launch {
            isLoading.value = true
            try {
                // For this MVP we treat the identifier as the university email.
                // Teammates can extend this to resolve University ID -> email via Firestore.
                // loginAs rejects (and signs back out) any non-student account.
                val user = authManager.loginAs(identifier, password, UserRole.STUDENT)
                // A failure to stamp the login time must not block a valid sign-in.
                runCatching { firestoreManager.updateLastLogin(user.uid) }
                onSuccess()
            } catch (e: FirebaseAuthInvalidUserException) {
                errorMessage.value = "No student account found with these credentials."
            } catch (e: FirebaseAuthInvalidCredentialsException) {
                errorMessage.value = "Incorrect University ID/email or password."
            } catch (e: FirebaseNetworkException) {
                errorMessage.value = "No connection. Check your network and try again."
            } catch (e: Exception) {
                errorMessage.value = e.userMessage("Login failed. Please try again.")
            } finally {
                isLoading.value = false
            }
        }
    }

    fun registerStudent(
        fullName: String,
        universityId: String,
        email: String,
        password: String,
        confirmPassword: String,
        onSuccess: () -> Unit
    ) {
        errorMessage.value = null

        val cleanName = fullName.trim()
        val cleanUniversityId = universityId.trim()
        val cleanEmail = email.trim()

        if (cleanName.isBlank() || cleanUniversityId.isBlank() || cleanEmail.isBlank() || password.isBlank()) {
            errorMessage.value = "Please fill in all fields."
            return
        }
        if (!isValidEmail(cleanEmail)) {
            errorMessage.value = "Enter a valid email address (e.g. you@university.edu)."
            return
        }
        if (password.length < 6) {
            errorMessage.value = "Password must be at least 6 characters."
            return
        }
        if (password != confirmPassword) {
            errorMessage.value = "Passwords do not match."
            return
        }
        if (isLoading.value) return

        viewModelScope.launch {
            isLoading.value = true
            try {
                // Best-effort: if the check itself fails (offline, rules), let the
                // sign-up proceed rather than locking everyone out over it. Firebase
                // Auth still guarantees the email is unique.
                val alreadyTaken = runCatching {
                    firestoreManager.isUniversityIdTaken(cleanUniversityId)
                }.getOrDefault(false)

                if (alreadyTaken) {
                    errorMessage.value = "This University ID is already registered."
                    return@launch
                }

                val user = authManager.registerWithEmail(cleanEmail, password)

                val student = Student(
                    uid = user.uid,
                    fullName = cleanName,
                    universityId = cleanUniversityId,
                    email = cleanEmail,
                    role = UserRole.STUDENT.firestoreValue
                )
                try {
                    firestoreManager.createStudentProfile(student)
                } catch (e: Exception) {
                    // students/{uid} is what makes this a student account; without it
                    // the email would be taken by an account no portal accepts.
                    authManager.discardNewAccount(user)
                    throw IllegalStateException(
                        "Couldn't save your student profile. " +
                            e.userMessage("Please try again."),
                        e
                    )
                }
                // Claim the ID so the next student gets the duplicate warning. Not
                // worth failing a completed sign-up over.
                runCatching { firestoreManager.reserveUniversityId(cleanUniversityId, user.uid) }

                onSuccess()
            } catch (e: FirebaseAuthUserCollisionException) {
                errorMessage.value = "An account with this email already exists."
            } catch (e: FirebaseAuthWeakPasswordException) {
                errorMessage.value = e.reason ?: "Please choose a stronger password."
            } catch (e: FirebaseNetworkException) {
                errorMessage.value = "No connection. Check your network and try again."
            } catch (e: Exception) {
                errorMessage.value = e.userMessage("Registration failed. Please try again.")
            } finally {
                isLoading.value = false
            }
        }
    }

    fun sendPasswordReset(email: String) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank()) {
            resetSucceeded.value = false
            resetStatusMessage.value = "Enter your email first."
            return
        }
        if (!isValidEmail(cleanEmail)) {
            resetSucceeded.value = false
            resetStatusMessage.value = "Enter a valid email address."
            return
        }
        if (isSendingReset.value) return

        isSendingReset.value = true
        resetStatusMessage.value = null
        authManager.sendPasswordReset(cleanEmail) { success, error ->
            isSendingReset.value = false
            resetSucceeded.value = success
            resetStatusMessage.value = if (success) {
                "Password reset email sent to $cleanEmail."
            } else {
                error ?: "Couldn't send reset email. Please try again."
            }
        }
    }

    fun clearResetStatus() {
        resetStatusMessage.value = null
        resetSucceeded.value = false
    }

    fun clearError() {
        if (errorMessage.value != null) errorMessage.value = null
    }

    private fun isValidEmail(value: String): Boolean = EMAIL_REGEX.matches(value)

    private companion object {
        // Deliberately a plain regex rather than android.util.Patterns so this
        // validation is also exercisable from a plain JVM unit test.
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
