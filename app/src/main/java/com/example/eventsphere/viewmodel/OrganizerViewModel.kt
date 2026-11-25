package com.eventsphere.app.viewmodel

import com.eventsphere.app.firebase.userMessage
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventsphere.app.firebase.OrganizerRepository
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.OrganizerEventStats
import com.eventsphere.app.model.OrganizerProfile
import com.eventsphere.app.model.parseEventCoordinates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The organizer's workspace: profile, dashboard (events and stats) and the create/edit
 * event form. Scoped to the whole nav graph and reset by [clearSession] on logout.
 * Managing one event (registrations, attendance, certificates, reviews, media) lives in
 * OrgEventManageViewModel, scoped to that screen.
 */
class OrganizerViewModel : ViewModel() {

    private val repo = OrganizerRepository()

    /**
     * Parent of all work done for the signed-in organizer, cancelled by [clearSession].
     * A child of viewModelScope's job, so it's also cancelled when the ViewModel is.
     */
    private var sessionJob = SupervisorJob(viewModelScope.coroutineContext[Job])
    private val sessionScope: CoroutineScope
        get() = CoroutineScope(viewModelScope.coroutineContext + sessionJob)

    /** Dashboard/profile load in progress. */
    var isLoading by mutableStateOf(false)
        private set

    /** The dashboard couldn't load; shown with a retry. */
    var loadError by mutableStateOf<String?>(null)
        private set

    /** Create/edit form submission in progress. */
    var isSaving by mutableStateOf(false)
        private set

    /** Create/edit form error. */
    var errorMessage by mutableStateOf<String?>(null)
        private set

    var currentUid by mutableStateOf<String?>(repo.currentUid())
        private set

    /**
     * This ViewModel is created with the app, before anyone signs in, and the login and
     * register screens sign in through OrganizerAuthViewModel (the only organizer auth path). Re-reading the live
     * session here keeps [currentUid] from staying null (or a previous user's).
     */
    private fun refreshCurrentUid(): String? {
        currentUid = repo.currentUid()
        return currentUid
    }

    var profile by mutableStateOf<OrganizerProfile?>(null)
        private set

    val organizerName: String get() = profile?.name?.ifBlank { null } ?: "Organizer"
    val clubName: String get() = profile?.clubName?.ifBlank { null } ?: "Club Workspace"

    val myEvents = mutableStateListOf<EventModel>()

    /** Registration/attendance counts per event ID. */
    var eventStats by mutableStateOf<Map<String, OrganizerEventStats>>(emptyMap())
        private set

    // Dashboard Stats
    var activeEventsCount by mutableIntStateOf(0)
        private set
    var totalRegistrations by mutableIntStateOf(0)
        private set
    var attendanceRate by mutableStateOf("0%")
        private set

    /** The event loaded into the edit form, or null when creating. */
    var editingEvent by mutableStateOf<EventModel?>(null)
        private set

    /**
     * This ViewModel outlives a session (it's scoped to the whole nav graph), so
     * everything tied to the signed-out organizer is reset for the next sign-in.
     * Signing out itself is done by SessionViewModel (FirebaseAuthManager.signOut).
     */
    fun clearSession() {
        // Stops loads and saves still running for the organizer who just logged out.
        // Otherwise a dashboard load finishing after logout wrote their profile and
        // events back in, and the next organizer to sign in briefly saw them.
        sessionJob.cancel()
        sessionJob = SupervisorJob(viewModelScope.coroutineContext[Job])
        isLoading = false
        isSaving = false
        currentUid = null
        profile = null
        myEvents.clear()
        eventStats = emptyMap()
        activeEventsCount = 0
        totalRegistrations = 0
        attendanceRate = "0%"
        editingEvent = null
        errorMessage = null
        loadError = null
    }

    fun loadDashboard() {
        val uid = refreshCurrentUid() ?: return
        sessionScope.launch {
            isLoading = true
            loadError = null
            try {
                profile = repo.fetchOrganizerProfile(uid)
                val events = repo.fetchOrganizerEvents(uid)
                myEvents.clear()
                myEvents.addAll(events)

                // The stats are a bonus on top of the event list; failing to count them
                // (e.g. rules on registrations) must not blank the whole dashboard.
                eventStats = runCatching { repo.fetchEventStats(events.map { it.eventId }) }
                    .getOrDefault(emptyMap())

                activeEventsCount = events.count { it.approvalStatus.equals("approved", ignoreCase = true) }
                val registered = eventStats.values.sumOf { it.registered }
                val present = eventStats.values.sumOf { it.present }
                totalRegistrations = registered
                // Was hard-coded to "87%" regardless of any real attendance.
                attendanceRate = if (registered > 0) "${present * 100 / registered}%" else "0%"
            } catch (e: CancellationException) {
                throw e // Logged out mid-load (clearSession); not an error to show.
            } catch (e: Exception) {
                loadError = e.userMessage("Couldn't load your dashboard.")
            } finally {
                isLoading = false
            }
        }
    }

    fun clearError() {
        errorMessage = null
    }

    /** Prepares the form: blank for a new event, or loads [eventId] for editing. */
    fun startEditing(eventId: String?) {
        errorMessage = null
        editingEvent = null
        if (eventId == null) return
        val uid = refreshCurrentUid() ?: return
        // Show what we already have immediately, then refresh from Firestore.
        editingEvent = myEvents.find { it.eventId == eventId }
        sessionScope.launch {
            try {
                val fresh = repo.fetchEvent(eventId, uid)
                if (fresh == null) {
                    errorMessage = "This event no longer exists or isn't yours to edit."
                } else {
                    editingEvent = fresh
                }
            } catch (e: CancellationException) {
                throw e // Logged out mid-load (clearSession); not an error to show.
            } catch (e: Exception) {
                if (editingEvent == null) errorMessage = e.userMessage("Couldn't load this event.")
            }
        }
    }

    /**
     * Creates a new event, or saves edits to [eventId]. Either way the event goes to
     * Teacher/Admin as "pending".
     */
    fun saveEvent(
        eventId: String?,
        title: String,
        description: String,
        category: String,
        venue: String,
        time: String,
        limit: String,
        latitude: String,
        longitude: String,
        bannerUri: Uri?,
        onDone: () -> Unit
    ) {
        if (isSaving) return
        val uid = refreshCurrentUid() ?: run {
            errorMessage = "Your session has ended. Please log in again."
            return
        }

        val cleanTitle = title.trim()
        val cleanVenue = venue.trim()
        if (cleanTitle.isBlank() || cleanVenue.isBlank()) {
            errorMessage = "Title and Venue are required"
            return
        }
        // Anything that isn't a whole number used to be saved silently as "no limit".
        val parsedLimit = if (limit.isBlank()) 0 else limit.trim().toIntOrNull()
        if (parsedLimit == null || parsedLimit < 0) {
            errorMessage = "Registration limit must be a whole number (0 for no limit)"
            return
        }
        val cleanCategory = category.trim().ifBlank { "General" }
        val coordinates = try {
            parseEventCoordinates(latitude, longitude)
        } catch (e: IllegalArgumentException) {
            errorMessage = e.message
            return
        }

        sessionScope.launch {
            isSaving = true
            errorMessage = null
            try {
                if (eventId == null) {
                    val event = EventModel(
                        title = cleanTitle,
                        description = description.trim(),
                        category = cleanCategory,
                        venue = cleanVenue,
                        time = time.trim(),
                        registrationLimit = parsedLimit,
                        capacity = parsedLimit,
                        latitude = coordinates?.first,
                        longitude = coordinates?.second
                    )
                    repo.createEvent(uid, event, bannerUri)
                } else {
                    repo.updateEvent(
                        organizerId = uid,
                        eventId = eventId,
                        title = cleanTitle,
                        description = description.trim(),
                        category = cleanCategory,
                        venue = cleanVenue,
                        time = time.trim(),
                        registrationLimit = parsedLimit,
                        coordinates = coordinates,
                        newBannerUri = bannerUri
                    )
                }
                editingEvent = null
                onDone()
                loadDashboard()
            } catch (e: CancellationException) {
                throw e // Logged out mid-load (clearSession); not an error to show.
            } catch (e: Exception) {
                errorMessage = (if (eventId == null) "Failed to create event: " else "Failed to save changes: ") +
                    (e.userMessage("please try again."))
            } finally {
                isSaving = false
            }
        }
    }
}
