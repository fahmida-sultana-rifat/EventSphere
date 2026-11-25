package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.FirestoreManager
import com.eventsphere.app.model.Student
import kotlinx.coroutines.launch

class ProfileViewModel @JvmOverloads constructor(
    private val authManager: FirebaseAuthManager = FirebaseAuthManager(),
    private val firestoreManager: FirestoreManager = FirestoreManager()
) : ViewModel() {

    var student = mutableStateOf<Student?>(null)
        private set
    var isLoading = mutableStateOf(true)
        private set
    var errorMessage = mutableStateOf<String?>(null)
        private set

    /** The signed-in account's email, available even when the Firestore profile isn't. */
    val authEmail: String? get() = authManager.currentUser?.email

    fun loadProfile() {
        val uid = authManager.currentUser?.uid
        if (uid == null) {
            isLoading.value = false
            return
        }
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            try {
                student.value = firestoreManager.getStudentProfile(uid)
            } catch (e: Exception) {
                errorMessage.value = e.userMessage("Couldn't load your profile.")
            } finally {
                isLoading.value = false
            }
        }
    }
}
