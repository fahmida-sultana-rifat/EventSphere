package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.firebase.FirestoreManager
import com.eventsphere.app.model.EventComment
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.ReviewModel
import kotlinx.coroutines.launch

class EventDetailViewModel @JvmOverloads constructor(
    private val authManager: FirebaseAuthManager = FirebaseAuthManager(),
    private val firestoreManager: FirestoreManager = FirestoreManager()
) : ViewModel() {

    var isLoading = mutableStateOf(true)
        private set
    var loadFailed = mutableStateOf(false)
        private set
    var event = mutableStateOf<EventModel?>(null)
        private set
    var comments = mutableStateOf<List<EventComment>>(emptyList())
        private set
    var isRegistered = mutableStateOf(false)
        private set
    /** Students registered so far, or null when that can't be read (see countRegistrations). */
    var registeredCount = mutableStateOf<Int?>(null)
        private set
    var isSaved = mutableStateOf(false)
        private set
    var isRegistering = mutableStateOf(false)
        private set
    var isPostingComment = mutableStateOf(false)
        private set
    var actionMessage = mutableStateOf<String?>(null)
        private set
    var reviews = mutableStateOf<List<ReviewModel>>(emptyList())
        private set
    /** The signed-in student's own review of this event, or null if they haven't written one. */
    var myReview = mutableStateOf<ReviewModel?>(null)
        private set
    var isSubmittingReview = mutableStateOf(false)
        private set

    fun loadEvent(eventId: String) {
        val uid = authManager.currentUser?.uid
        viewModelScope.launch {
            isLoading.value = true
            loadFailed.value = false
            try {
                // Null for an event students can't see (missing, pending or rejected);
                // its thread and registration state aren't loaded either.
                val loaded = firestoreManager.getEventById(eventId)
                event.value = loaded
                if (loaded == null) return@launch
                registeredCount.value = firestoreManager.countRegistrations(eventId)
                comments.value = firestoreManager.getComments(eventId)
                if (uid != null) {
                    isRegistered.value = firestoreManager.isRegisteredForEvent(uid, eventId)
                    isSaved.value = firestoreManager.getSavedEventIds(uid).contains(eventId)
                }
                // Reviews are extra: if they can't be read, the rest of the page still shows.
                val loadedReviews = runCatching { firestoreManager.getReviews(eventId) }.getOrDefault(emptyList())
                reviews.value = loadedReviews
                myReview.value = loadedReviews.firstOrNull { uid != null && it.studentUid == uid }
            } catch (e: Exception) {
                loadFailed.value = true
                actionMessage.value = e.userMessage("Couldn't load this event.")
            } finally {
                isLoading.value = false
            }
        }
    }

    fun registerForEvent(eventId: String) {
        val uid = authManager.currentUser?.uid ?: run {
            actionMessage.value = "Please log in again to register."
            return
        }
        if (isRegistered.value || isRegistering.value) return
        // Only an event loaded through getEventById (i.e. one students may see) can be
        // registered for; it's null for pending, rejected or missing events.
        if (event.value?.eventId != eventId) {
            actionMessage.value = "This event isn't open for registration."
            return
        }
        // The organizer's registration limit, enforced whenever the count is known.
        if (isFull()) {
            actionMessage.value = "This event is full."
            return
        }

        viewModelScope.launch {
            isRegistering.value = true
            try {
                // Registering is a Student action: the account must have a student
                // profile, not just be signed in. The profile also supplies the name
                // shown in the organizer's registration list.
                val student = firestoreManager.getStudentProfile(uid)
                if (student == null) {
                    actionMessage.value = "Only student accounts can register for events."
                    return@launch
                }
                firestoreManager.registerStudentForEvent(uid, eventId, student.fullName)
                isRegistered.value = true
                // Counted from registrations on the next load; reflect this one now.
                registeredCount.value = registeredCount.value?.plus(1)
                actionMessage.value = "You're registered for this event."
            } catch (e: Exception) {
                actionMessage.value = e.userMessage("Registration failed. Please try again.")
            } finally {
                isRegistering.value = false
            }
        }
    }

    fun toggleSaved(eventId: String) {
        val uid = authManager.currentUser?.uid ?: return
        val newValue = !isSaved.value
        isSaved.value = newValue // optimistic UI update
        viewModelScope.launch {
            try {
                firestoreManager.toggleSavedEvent(uid, eventId, currentlySaved = !newValue)
            } catch (e: Exception) {
                isSaved.value = !newValue // revert on failure
                actionMessage.value = "Couldn't update your saved events."
            }
        }
    }

    /** [onPosted] runs only after the write lands, so the UI can keep the student's
     *  typed text if posting fails instead of silently losing it. */
    fun postComment(eventId: String, text: String, onPosted: () -> Unit = {}) {
        val uid = authManager.currentUser?.uid ?: return
        if (text.isBlank() || isPostingComment.value) return
        // Same rule as registering: only on an event students may see.
        if (event.value?.eventId != eventId) {
            actionMessage.value = "Comments aren't open for this event."
            return
        }

        viewModelScope.launch {
            isPostingComment.value = true
            try {
                // Posting is a Student action; any other signed-in account is refused.
                val student = firestoreManager.getStudentProfile(uid)
                if (student == null) {
                    actionMessage.value = "Only student accounts can comment on events."
                    return@launch
                }
                val comment = EventComment(
                    commentId = java.util.UUID.randomUUID().toString(),
                    authorUid = uid,
                    authorName = student.fullName.ifBlank { "Student" },
                    text = text.trim(),
                    postedAt = System.currentTimeMillis()
                )
                firestoreManager.addComment(eventId, comment)
                // A reload that finished meanwhile may already hold it; the thread is keyed
                // by commentId, and a duplicate key crashes the list.
                if (comments.value.none { it.commentId == comment.commentId }) {
                    comments.value = comments.value + comment
                }
                onPosted()
            } catch (e: Exception) {
                actionMessage.value = e.userMessage("Couldn't post your comment.")
            } finally {
                isPostingComment.value = false
            }
        }
    }

    /**
     * Saves the student's review (new or edited). Only a registered student can review,
     * matching firestore.rules. [onSaved] runs after the write lands.
     */
    fun submitReview(eventId: String, rating: Int, comment: String, onSaved: () -> Unit = {}) {
        val uid = authManager.currentUser?.uid ?: run {
            actionMessage.value = "Please log in again to review."
            return
        }
        if (isSubmittingReview.value) return
        if (rating !in 1..5) {
            actionMessage.value = "Tap a star to rate the event."
            return
        }
        val cleanComment = comment.trim()
        if (cleanComment.length > MAX_REVIEW_LENGTH) {
            actionMessage.value = "Keep your review under $MAX_REVIEW_LENGTH characters."
            return
        }
        if (event.value?.eventId != eventId || !isRegistered.value) {
            actionMessage.value = "Register for this event to review it."
            return
        }

        viewModelScope.launch {
            isSubmittingReview.value = true
            try {
                val student = firestoreManager.getStudentProfile(uid)
                if (student == null) {
                    actionMessage.value = "Only student accounts can review events."
                    return@launch
                }
                val wasEdit = myReview.value != null
                firestoreManager.saveReview(
                    uid = uid,
                    eventId = eventId,
                    studentName = student.fullName.ifBlank { "Student" },
                    rating = rating,
                    comment = cleanComment,
                    createdAt = myReview.value?.createdAt
                )
                val updated = firestoreManager.getReviews(eventId)
                reviews.value = updated
                myReview.value = updated.firstOrNull { it.studentUid == uid }
                actionMessage.value = if (wasEdit) "Your review was updated." else "Thanks for your review!"
                onSaved()
            } catch (e: Exception) {
                actionMessage.value = e.userMessage("Couldn't save your review.")
            } finally {
                isSubmittingReview.value = false
            }
        }
    }

    /** True when the event has a registration limit and the known count has reached it. */
    fun isFull(): Boolean {
        val capacity = event.value?.capacity ?: 0
        val count = registeredCount.value ?: return false
        return capacity > 0 && count >= capacity
    }

    fun clearActionMessage() {
        actionMessage.value = null
    }

    companion object {
        /** Same limit as firestore.rules' reviews match. */
        const val MAX_REVIEW_LENGTH = 500
    }
}
