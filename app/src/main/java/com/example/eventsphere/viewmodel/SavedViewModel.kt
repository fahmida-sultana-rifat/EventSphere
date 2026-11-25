package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.FirestoreManager
import com.eventsphere.app.model.EventModel
import kotlinx.coroutines.launch

class SavedViewModel @JvmOverloads constructor(
    private val authManager: FirebaseAuthManager = FirebaseAuthManager(),
    private val firestoreManager: FirestoreManager = FirestoreManager()
) : ViewModel() {

    var isLoading = mutableStateOf(true)
        private set
    var errorMessage = mutableStateOf<String?>(null)
        private set
    var savedEvents = mutableStateOf<List<EventModel>>(emptyList())
        private set

    fun loadSavedEvents() {
        val uid = authManager.currentUser?.uid
        if (uid == null) {
            isLoading.value = false
            return
        }
        viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            try {
                savedEvents.value = firestoreManager.getSavedEvents(uid)
            } catch (e: Exception) {
                errorMessage.value = e.userMessage("Couldn't load your saved events.")
            } finally {
                isLoading.value = false
            }
        }
    }

    fun unsave(eventId: String) {
        val uid = authManager.currentUser?.uid ?: return
        val previous = savedEvents.value
        val removedIndex = previous.indexOfFirst { it.eventId == eventId }
        if (removedIndex < 0) return

        savedEvents.value = previous.filterNot { it.eventId == eventId }
        viewModelScope.launch {
            try {
                firestoreManager.toggleSavedEvent(uid, eventId, currentlySaved = true)
            } catch (e: Exception) {
                // Put the row back exactly where it was rather than leaving the UI
                // showing an unsave that never actually happened.
                savedEvents.value = previous
                errorMessage.value = "Couldn't remove that event. Please try again."
            }
        }
    }

    fun clearError() {
        errorMessage.value = null
    }
}
