package com.eventsphere.app.viewmodel

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.FirestoreManager
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.firebase.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ExploreViewModel @JvmOverloads constructor(
    private val authManager: FirebaseAuthManager = FirebaseAuthManager(),
    private val firestoreManager: FirestoreManager = FirestoreManager()
) : ViewModel() {

    var isLoading = mutableStateOf(true)
        private set
    /** A failure to load the list — rendered as a full retry state. */
    var loadError = mutableStateOf<String?>(null)
        private set
    /** A failure of something the student just did — rendered as a snackbar. */
    var actionMessage = mutableStateOf<String?>(null)
        private set
    var events = mutableStateOf<List<EventModel>>(emptyList())
        private set
    var savedEventIds = mutableStateOf<Set<String>>(emptySet())
        private set

    private var searchJob: Job? = null

    fun search(category: String, queryText: String) {
        // Cancel any in-flight search so a slow earlier query can't overwrite the
        // results of a newer one.
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            isLoading.value = true
            loadError.value = null
            try {
                events.value = firestoreManager.searchEvents(category, queryText)
                isLoading.value = false
            } catch (e: CancellationException) {
                // Replaced by a newer search. This used to land in the catch below and
                // blank the list and show "Job was cancelled" as an error while the new
                // search was still running (which then never cleared that error). The
                // newer search owns isLoading/loadError, so leave them alone.
                throw e
            } catch (e: Exception) {
                events.value = emptyList()
                loadError.value = e.userMessage("Couldn't load events.")
                isLoading.value = false
            }
        }
    }

    fun loadSavedIds() {
        val uid = authManager.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                savedEventIds.value = firestoreManager.getSavedEventIds(uid).toSet()
            } catch (e: Exception) {
                // Bookmarks are non-critical here; the list still renders unsaved.
            }
        }
    }

    fun toggleSaved(eventId: String) {
        val uid = authManager.currentUser?.uid ?: return
        val currentlySaved = savedEventIds.value.contains(eventId)
        savedEventIds.value =
            if (currentlySaved) savedEventIds.value - eventId else savedEventIds.value + eventId
        viewModelScope.launch {
            try {
                firestoreManager.toggleSavedEvent(uid, eventId, currentlySaved)
            } catch (e: Exception) {
                savedEventIds.value =
                    if (currentlySaved) savedEventIds.value + eventId else savedEventIds.value - eventId
                actionMessage.value = "Couldn't update your saved events."
            }
        }
    }

    fun clearActionMessage() {
        actionMessage.value = null
    }
}
