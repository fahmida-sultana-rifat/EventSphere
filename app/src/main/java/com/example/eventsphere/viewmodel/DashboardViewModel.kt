package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.FirestoreManager
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.Student
import com.eventsphere.app.model.UpcomingEvent
import kotlinx.coroutines.launch

class DashboardViewModel @JvmOverloads constructor(
    private val authManager: FirebaseAuthManager = FirebaseAuthManager(),
    private val firestoreManager: FirestoreManager = FirestoreManager()
) : ViewModel() {

    var isLoading = mutableStateOf(true)
        private set
    /** A failure to load the screen at all — rendered as a full retry state. */
    var loadError = mutableStateOf<String?>(null)
        private set
    /** A failure of something the student just did — rendered as a snackbar. */
    var actionMessage = mutableStateOf<String?>(null)
        private set
    var student = mutableStateOf<Student?>(null)
        private set
    var featuredEvent = mutableStateOf<EventModel?>(null)
        private set
    var upcomingEvents = mutableStateOf<List<UpcomingEvent>>(emptyList())
        private set
    var savedEventIds = mutableStateOf<Set<String>>(emptySet())
        private set

    fun loadDashboard() {
        val uid = authManager.currentUser?.uid
        viewModelScope.launch {
            isLoading.value = true
            loadError.value = null
            // Firestore throws on no network or a rules rejection. Without this the
            // exception escapes viewModelScope and takes the whole app down.
            try {
                if (uid != null) {
                    student.value = firestoreManager.getStudentProfile(uid)
                    savedEventIds.value = firestoreManager.getSavedEventIds(uid).toSet()
                }
                featuredEvent.value = firestoreManager.getFeaturedEvent()
                upcomingEvents.value = firestoreManager.getUpcomingEvents()
            } catch (e: Exception) {
                loadError.value = e.userMessage("Couldn't load your dashboard.")
            } finally {
                isLoading.value = false
            }
        }
    }

    fun toggleSaved(eventId: String) {
        val uid = authManager.currentUser?.uid ?: return
        val currentlySaved = savedEventIds.value.contains(eventId)
        // Optimistic update, reverted below if the write doesn't land.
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
