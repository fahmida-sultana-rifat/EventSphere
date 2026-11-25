package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.TeacherRepository
import com.eventsphere.app.model.ClubModel
import com.eventsphere.app.model.CommentRemovalRequest
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.OrganizerAccount
import com.eventsphere.app.model.TeacherProfile
import com.eventsphere.app.model.TeacherStats
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

/**
 * State for the Teacher/Admin panel. Scoped to the panel's navigation entry, so a new
 * sign-in always starts from a fresh instance.
 *
 * Each page has its own loading and error state, so a slow or failed load shows as
 * such instead of as an empty list ("No pending events.") or a screen of zeros.
 */
class TeacherViewModel : ViewModel() {

    private val repo = TeacherRepository()

    var profile by mutableStateOf<TeacherProfile?>(null)
        private set

    /** Set when the signed-in account is missing or doesn't have the Teacher/Admin role. */
    var accessDenied by mutableStateOf(false)
        private set

    /** One-off feedback ("Club added successfully", errors), shown as a Toast by the panel. */
    var message by mutableStateOf<String?>(null)
        private set

    var stats by mutableStateOf(TeacherStats())
        private set
    var statsLoading by mutableStateOf(false)
        private set
    /** True once stats have loaded at least once, so the first load shows a spinner, not zeros. */
    var statsLoaded by mutableStateOf(false)
        private set
    var statsError by mutableStateOf<String?>(null)
        private set

    var clubsLoading by mutableStateOf(true)
        private set
    var clubsError by mutableStateOf<String?>(null)
        private set

    var organizersLoading by mutableStateOf(false)
        private set
    var organizersError by mutableStateOf<String?>(null)
        private set

    var pendingLoading by mutableStateOf(false)
        private set
    var pendingError by mutableStateOf<String?>(null)
        private set

    var requestsLoading by mutableStateOf(false)
        private set
    var requestsError by mutableStateOf<String?>(null)
        private set

    /** A club add/edit is being saved; the dialog stays open and can't submit twice. */
    var isSavingClub by mutableStateOf(false)
        private set

    /**
     * IDs (event, request, club or organizer) with a write in flight, so their buttons
     * are disabled and a double tap can't approve, reject or delete twice.
     */
    val busyIds = mutableStateListOf<String>()

    val clubs = mutableStateListOf<ClubModel>()
    val organizers = mutableStateListOf<OrganizerAccount>()
    val pendingEvents = mutableStateListOf<EventModel>()
    val removalRequests = mutableStateListOf<CommentRemovalRequest>()

    private var clubsListener: ListenerRegistration? = null

    init {
        startClubsListener()
    }

    /**
     * Starts the live clubs list once the account is confirmed as Teacher/Admin, like
     * every other load here. It used to start on construction, before any role check.
     */
    private fun startClubsListener() {
        clubsLoading = true
        clubsError = null
        viewModelScope.launch {
            if (requireProfile() == null) {
                clubsLoading = false
                // accessDenied sends the panel back to Home; otherwise the role couldn't
                // be checked (e.g. offline), which the Clubs page offers to retry.
                if (!accessDenied) clubsError = "Couldn't verify your Teacher/Admin access."
                return@launch
            }
            listenToClubs()
        }
    }

    private fun listenToClubs() {
        clubsListener?.remove()
        clubsLoading = true
        clubsError = null
        clubsListener = repo.listenToClubs(
            onChange = {
                clubs.clear()
                clubs.addAll(it)
                clubsLoading = false
                clubsError = null
            },
            onError = {
                clubsLoading = false
                // Shown on the Clubs page with a retry, instead of "No clubs found."
                clubsError = it.userMessage("Failed to load clubs")
            }
        )
    }

    fun retryClubs() = startClubsListener()

    /**
     * The signed-in teacher, read from Firestore on first use. Looked up from the live
     * auth session rather than captured at construction, so it's never a previous user.
     */
    private suspend fun requireProfile(): TeacherProfile? {
        profile?.let { return it }

        val uid = repo.currentUid()
        val loaded = if (uid == null) null else {
            try {
                repo.fetchTeacherProfile(uid)
            } catch (e: Exception) {
                message = e.userMessage("Unable to check user role")
                return null
            }
        }

        if (loaded == null) {
            accessDenied = true
        }
        profile = loaded
        return loaded
    }

    /**
     * Runs [block] for the signed-in teacher with [id] marked busy for the duration,
     * ignoring repeat taps and turning failures into a [message].
     */
    private fun withBusy(id: String, errorText: String, block: suspend (TeacherProfile) -> Unit) {
        if (id in busyIds) return
        busyIds.add(id)
        viewModelScope.launch {
            try {
                val teacher = requireProfile() ?: return@launch
                block(teacher)
            } catch (e: Exception) {
                message = e.userMessage(errorText)
            } finally {
                busyIds.remove(id)
            }
        }
    }

    fun clearMessage() {
        message = null
    }

    // --- Dashboard / Reports ---

    fun loadStats() {
        if (statsLoading) return
        viewModelScope.launch {
            requireProfile() ?: return@launch
            statsLoading = true
            statsError = null
            try {
                stats = repo.fetchStats()
                statsLoaded = true
            } catch (e: Exception) {
                statsError = e.userMessage("Failed to load statistics")
            } finally {
                statsLoading = false
            }
        }
    }

    // --- Clubs ---

    /** Runs a club save once at a time; [isSavingClub] always resets, even on failure. */
    private fun saveClub(errorText: String, block: suspend (TeacherProfile) -> Unit) {
        if (isSavingClub) return
        isSavingClub = true
        viewModelScope.launch {
            try {
                val teacher = requireProfile() ?: return@launch
                block(teacher)
            } catch (e: Exception) {
                message = e.userMessage(errorText)
            } finally {
                isSavingClub = false
            }
        }
    }

    fun addClub(name: String, description: String, onSuccess: () -> Unit) =
        saveClub("Failed to add club") { teacher ->
            repo.addClub(name, description, createdBy = teacher.uid)
            message = "Club added successfully"
            onSuccess()
        }

    fun updateClub(clubId: String, name: String, description: String, onSuccess: () -> Unit) =
        saveClub("Failed to update club") {
            repo.updateClub(clubId, name, description)
            message = "Club updated successfully"
            onSuccess()
        }

    fun deleteClub(clubId: String) = withBusy(clubId, "Delete failed") {
        repo.deleteClub(clubId)
        message = "Club deleted"
    }

    // --- Organizers ---

    fun loadOrganizers() {
        viewModelScope.launch {
            requireProfile() ?: return@launch
            organizersLoading = true
            organizersError = null
            try {
                val result = repo.fetchOrganizers()
                organizers.clear()
                organizers.addAll(result)
            } catch (e: Exception) {
                organizersError = e.userMessage("Failed to load organizers")
            } finally {
                organizersLoading = false
            }
        }
    }

    fun assignOrganizer(organizer: OrganizerAccount, club: ClubModel, onSuccess: () -> Unit) =
        withBusy(organizer.uid, "Assignment failed") {
            repo.assignOrganizerToClub(organizer, club)
            message = "Organizer assigned successfully"
            onSuccess()
            loadOrganizers()
        }

    // --- Event approvals ---

    fun loadPendingEvents() {
        viewModelScope.launch {
            requireProfile() ?: return@launch
            pendingLoading = true
            pendingError = null
            try {
                val result = repo.fetchPendingEvents()
                pendingEvents.clear()
                pendingEvents.addAll(result)
            } catch (e: Exception) {
                pendingError = e.userMessage("Failed to load events")
            } finally {
                pendingLoading = false
            }
        }
    }

    fun approveEvent(eventId: String) = reviewEvent(eventId, "approved", "Event approved", "Approval failed")

    fun rejectEvent(eventId: String) = reviewEvent(eventId, "rejected", "Event rejected", "Rejection failed")

    private fun reviewEvent(eventId: String, status: String, doneText: String, errorText: String) =
        withBusy(eventId, errorText) { teacher ->
            try {
                repo.updateEventApprovalStatus(teacher, eventId, status)
                message = doneText
                // Drop it from the list right away rather than waiting for the reload.
                pendingEvents.removeAll { it.eventId == eventId }
            } finally {
                // Reloaded after a failure too: an event deleted meanwhile used to stay
                // in the list, failing again on every tap.
                loadPendingEvents()
            }
        }

    // --- Comment removal ---

    fun loadRemovalRequests() {
        viewModelScope.launch {
            requireProfile() ?: return@launch
            requestsLoading = true
            requestsError = null
            try {
                val result = repo.fetchPendingCommentRemovalRequests()
                removalRequests.clear()
                removalRequests.addAll(result)
            } catch (e: Exception) {
                requestsError = e.userMessage("Failed to load requests")
            } finally {
                requestsLoading = false
            }
        }
    }

    fun approveCommentRemoval(request: CommentRemovalRequest) =
        withBusy(request.requestId, "Approval failed") { teacher ->
            try {
                repo.approveCommentRemoval(teacher, request)
                message = "Comment removal approved"
                removalRequests.removeAll { it.requestId == request.requestId }
            } finally {
                // Also after a failure, e.g. a request already handled or deleted.
                loadRemovalRequests()
            }
        }

    fun rejectCommentRemoval(request: CommentRemovalRequest) =
        withBusy(request.requestId, "Rejection failed") { teacher ->
            try {
                repo.rejectCommentRemoval(teacher, request)
                message = "Removal request rejected"
                removalRequests.removeAll { it.requestId == request.requestId }
            } finally {
                loadRemovalRequests()
            }
        }

    override fun onCleared() {
        clubsListener?.remove()
        super.onCleared()
    }
}
