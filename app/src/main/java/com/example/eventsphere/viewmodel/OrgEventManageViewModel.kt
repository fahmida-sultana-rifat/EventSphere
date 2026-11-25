package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.OrganizerRepository
import com.eventsphere.app.model.AttendanceModel
import com.eventsphere.app.model.CertificateModel
import com.eventsphere.app.model.CommentModel
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.RegistrationModel
import com.eventsphere.app.model.ReviewModel
import kotlinx.coroutines.launch

/**
 * One event's management screen: registrations, attendance, certificates, reviews and
 * comments, and post-event media. Scoped to that screen's navigation entry, so opening
 * another event always starts clean instead of flashing the previous one.
 */
class OrgEventManageViewModel : ViewModel() {

    private val repo = OrganizerRepository()

    /** True until the first load finishes, so the screen never shows "not found" early. */
    var isLoading by mutableStateOf(true)
        private set

    /** A media upload is in progress. */
    var isPublishing by mutableStateOf(false)
        private set

    /** The event itself couldn't be loaded (as opposed to not existing). */
    var loadFailed by mutableStateOf(false)
        private set

    /** Transient failures, shown as a snackbar. */
    var errorMessage by mutableStateOf<String?>(null)
        private set

    var event by mutableStateOf<EventModel?>(null)
        private set

    val registrations = mutableStateListOf<RegistrationModel>()
    val attendance = mutableStateListOf<AttendanceModel>()
    val certificates = mutableStateListOf<CertificateModel>()
    val comments = mutableStateListOf<CommentModel>()
    val reviews = mutableStateListOf<ReviewModel>()

    /** Students marked present, the figure the header and certificates use. */
    val presentCount: Int get() = attendance.count { it.status.equals("present", ignoreCase = true) }

    private var loadedEventId: String? = null

    fun loadEventData(eventId: String) {
        val uid = repo.currentUid()
        if (uid == null) {
            isLoading = false
            loadFailed = true
            errorMessage = "Your session has ended. Please log in again."
            return
        }
        loadedEventId = eventId
        viewModelScope.launch {
            isLoading = true
            loadFailed = false
            try {
                // Read the event directly (and check it's this organizer's) rather than
                // re-downloading every event and hoping the list had already loaded.
                event = repo.fetchEvent(eventId, uid)
            } catch (e: Exception) {
                loadFailed = true
                errorMessage = e.userMessage("Couldn't load this event.")
                isLoading = false
                return@launch
            }

            if (event != null) {
                // Each list loads on its own, so e.g. a rules problem on reviews doesn't
                // also hide registrations and attendance.
                refreshRegistrations(eventId)
                refreshAttendance(eventId)
                refreshCertificates(eventId)
                refreshComments(eventId, uid)
                runCatching { repo.fetchReviews(eventId) }
                    .onSuccess { reviews.clear(); reviews.addAll(it) }
                    .onFailure { report(it, "Couldn't load reviews.") }
            }
            isLoading = false
        }
    }

    fun retry() {
        loadedEventId?.let { loadEventData(it) }
    }

    fun clearError() {
        errorMessage = null
    }

    private fun report(e: Throwable, fallback: String) {
        if (errorMessage == null) errorMessage = e.userMessage(fallback)
    }

    private suspend fun refreshRegistrations(eventId: String) {
        runCatching { repo.fetchRegistrations(eventId) }
            .onSuccess { registrations.clear(); registrations.addAll(it) }
            .onFailure { report(it, "Couldn't load registrations.") }
    }

    private suspend fun refreshAttendance(eventId: String) {
        runCatching { repo.fetchAttendance(eventId) }
            .onSuccess { attendance.clear(); attendance.addAll(it) }
            .onFailure { report(it, "Couldn't load attendance.") }
    }

    private suspend fun refreshCertificates(eventId: String) {
        runCatching { repo.fetchCertificates(eventId) }
            .onSuccess { certificates.clear(); certificates.addAll(it) }
            .onFailure { report(it, "Couldn't load certificates.") }
    }

    /** Comments, with each one's removal status taken from this organizer's requests. */
    private suspend fun refreshComments(eventId: String, uid: String) {
        runCatching { repo.fetchComments(eventId) }
            .onSuccess { loaded ->
                val statuses = runCatching { repo.fetchRemovalStatuses(eventId, uid) }.getOrDefault(emptyMap())
                comments.clear()
                comments.addAll(loaded.map { c -> statuses[c.commentId]?.let { c.copy(removalStatus = it) } ?: c })
            }
            .onFailure { report(it, "Couldn't load comments.") }
    }

    /**
     * Shows the new status straight away, then saves it. Each tap used to reload the
     * whole list after its write, and with quick taps those reloads could land out of
     * order and show a status other than the last one tapped. Firestore applies this
     * client's writes in order, so the last tap is also what gets stored.
     */
    fun markAttendance(studentId: String, status: String) {
        val eventId = event?.eventId ?: return
        val uid = repo.currentUid() ?: return
        if (studentId.isBlank()) return

        val previous = attendance.toList()
        val marked = AttendanceModel(
            attendanceId = "${eventId}_$studentId",
            eventId = eventId,
            studentId = studentId,
            status = status,
            markedBy = uid
        )
        val index = attendance.indexOfFirst { it.studentId == studentId }
        if (index >= 0) attendance[index] = marked else attendance.add(marked)

        viewModelScope.launch {
            try {
                repo.markAttendance(eventId, studentId, status, uid)
            } catch (e: Exception) {
                attendance.clear()
                attendance.addAll(previous)
                errorMessage = e.userMessage("Couldn't update attendance.")
            }
        }
    }

    /** Marked issued straight away, so the button can't be tapped twice while saving. */
    fun issueCertificate(studentId: String) {
        val eventId = event?.eventId ?: return
        val uid = repo.currentUid() ?: return
        if (studentId.isBlank() || certificates.any { it.studentId == studentId }) return

        val issued = CertificateModel(
            certificateId = "${eventId}_$studentId",
            eventId = eventId,
            studentId = studentId,
            issuedBy = uid
        )
        certificates.add(issued)

        viewModelScope.launch {
            try {
                repo.issueCertificate(eventId, studentId, uid)
            } catch (e: Exception) {
                certificates.remove(issued)
                errorMessage = e.userMessage("Couldn't issue the certificate.")
            }
        }
    }

    fun addPostEventMedia(mediaUri: Uri, caption: String, onDone: () -> Unit) {
        val eventId = event?.eventId ?: return
        val uid = repo.currentUid() ?: return
        if (isPublishing) return
        viewModelScope.launch {
            isPublishing = true
            try {
                repo.addPostEventMedia(eventId, mediaUri, caption.trim())
                // Refresh event to get updated media URL
                repo.fetchEvent(eventId, uid)?.let { event = it }
                onDone()
            } catch (e: Exception) {
                errorMessage = e.userMessage("Couldn't publish the update.")
            } finally {
                isPublishing = false
            }
        }
    }

    fun requestCommentRemoval(commentId: String) {
        val eventId = event?.eventId ?: return
        val uid = repo.currentUid() ?: return
        viewModelScope.launch {
            try {
                repo.requestCommentRemoval(eventId, commentId, uid)
                refreshComments(eventId, uid)
            } catch (e: Exception) {
                errorMessage = e.userMessage("Couldn't send the removal request.")
            }
        }
    }
}
