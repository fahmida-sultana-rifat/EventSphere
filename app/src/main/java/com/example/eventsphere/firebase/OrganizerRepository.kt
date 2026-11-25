package com.eventsphere.app.firebase

import android.net.Uri
import com.eventsphere.app.model.AttendanceModel
import com.eventsphere.app.model.CertificateModel
import com.eventsphere.app.model.CommentModel
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.OrganizerEventStats
import com.eventsphere.app.model.OrganizerProfile
import com.eventsphere.app.model.RegistrationModel
import com.eventsphere.app.model.ReviewModel
import com.eventsphere.app.model.UserRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

/**
 * Firestore/Storage access for the Organizer module. Account creation, sign-in and
 * sign-out go through FirebaseAuthManager, like every other role.
 */
class OrganizerRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()

    fun currentUid(): String? {
        return auth.currentUser?.uid
    }

    /**
     * Writes the organizer role (users/{uid}) and club request (club_members/{uid}) for
     * an account FirebaseAuthManager just created. Both documents go in one batch, so an
     * account never ends up with a role but no club, or a club but no role.
     *
     * `clubId` starts blank and is only ever the ID of a `clubs` document, set when a
     * Teacher/Admin assigns one (TeacherRepository.assignOrganizerToClub). It used to be
     * a random ID matching no club, so the Teacher/Admin panel showed every new
     * organizer as already assigned. The club they typed is kept as `requestedClubName`.
     */
    suspend fun createOrganizerProfile(
        uid: String,
        name: String,
        email: String,
        clubName: String,
        teacherCode: String
    ) {
        val clubId = ""
        val batch = db.batch()

        batch.set(
            db.collection("users").document(uid),
            mapOf(
                "name" to name,
                "email" to email,
                "role" to UserRole.ORGANIZER.firestoreValue,
                "clubId" to clubId,
                "teacherCode" to teacherCode,
                "createdAt" to Date()
            )
        )

        batch.set(
            db.collection("club_members").document(uid),
            mapOf(
                "userId" to uid,
                "clubId" to clubId,
                "requestedClubName" to clubName,
                "teacherCode" to teacherCode,
                "role" to UserRole.ORGANIZER.firestoreValue
            )
        )

        batch.commit().await()
    }

    /**
     * club_members is where registration and Teacher/Admin club assignment both write the
     * club; users/{uid} also gets clubId/clubName when a Teacher/Admin assigns one, so it
     * is the fallback.
     *
     * The club name is the assigned club's (`clubName`, written on assignment) when there
     * is one, else the club the organizer asked for at registration
     * (`requestedClubName`). Older assignments overwrote `requestedClubName` with the
     * assigned name, so those documents still read correctly.
     */
    suspend fun fetchOrganizerProfile(uid: String): OrganizerProfile {
        val userDoc = db.collection("users").document(uid).get().await()
        val clubDoc = db.collection("club_members").document(uid).get().await()

        fun String?.orBlank() = this?.trim().orEmpty()

        return OrganizerProfile(
            uid = uid,
            // `fullName` is what the Student module and the original Teacher/Admin
            // module call it; organizer registration writes `name`.
            name = userDoc.text("name").orBlank().ifBlank { userDoc.text("fullName").orBlank() },
            email = userDoc.text("email").orBlank().ifBlank { auth.currentUser?.email.orEmpty() },
            clubId = clubDoc.text("clubId").orBlank().ifBlank { userDoc.text("clubId").orBlank() },
            clubName = clubDoc.text("clubName").orBlank()
                .ifBlank { userDoc.text("clubName").orBlank() }
                .ifBlank { clubDoc.text("requestedClubName").orBlank() },
            teacherCode = userDoc.text("teacherCode").orBlank()
                .ifBlank { clubDoc.text("teacherCode").orBlank() }
        )
    }

    private suspend fun uploadImage(
        uri: Uri,
        path: String
    ): String {
        val ref = storage.reference.child(path)
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString()
    }

    /**
     * Creating and editing events are Organizer actions. OrganizerViewModel lives for the
     * whole nav graph, so the role is confirmed here at write time rather than trusting
     * that only the Organizer screens (behind RoleGuard) ever call it.
     */
    private suspend fun requireOrganizer(uid: String) {
        val role = UserRole.fromFirestore(
            db.collection("users").document(uid).get().await().text("role")
        )
        if (role != UserRole.ORGANIZER) throw WrongRoleException(UserRole.ORGANIZER)
    }

    /** The shared event mapping every module uses (firebase/EventDocuments.kt). */
    private fun DocumentSnapshot.toEvent(): EventModel? = toEventModel()

    /**
     * Creates a pending event for Teacher/Admin approval. The club and teacher code come
     * from the organizer's stored profile rather than from screen state, so an event
     * created before the dashboard finished loading still gets the real club.
     */
    suspend fun createEvent(
        organizerId: String,
        event: EventModel,
        bannerUri: Uri?
    ): String {
        requireOrganizer(organizerId)
        val eventId = UUID.randomUUID().toString()
        val profile = fetchOrganizerProfile(organizerId)

        val bannerUrl = bannerUri?.let {
            uploadImage(it, "event_banners/$eventId.jpg")
        } ?: ""

        val finalEvent = event.copy(
            eventId = eventId,
            organizerId = organizerId,
            clubId = profile.clubId,
            clubName = profile.clubName,
            teacherCode = profile.teacherCode,
            // The Student portal displays dateLabel; mirror the organizer's time into it.
            dateLabel = event.dateLabel.ifBlank { event.time },
            bannerUrl = bannerUrl,
            imageUrl = bannerUrl, // Sync with Student model field
            approvalStatus = EventApproval.PENDING,
            // Stamped at creation; EventModel no longer defaults it to "now" on read.
            createdAt = event.createdAt ?: Date()
        )

        db.collection("events")
            .document(eventId)
            .set(finalEvent)
            .await()

        return eventId
    }

    /** One of this organizer's events, or null if it doesn't exist or belongs to someone else. */
    suspend fun fetchEvent(eventId: String, organizerId: String): EventModel? {
        if (eventId.isBlank()) return null
        val doc = db.collection("events").document(eventId).get().await()
        if (!doc.exists()) return null
        val event = doc.toEvent() ?: return null
        return event.takeIf { it.organizerId == organizerId }
    }

    /**
     * Saves an organizer's edits and sends the event back to "pending", so a
     * Teacher/Admin re-approves the changed details before students see them again.
     * Registrations, attendance, certificates, comments and media are untouched.
     */
    suspend fun updateEvent(
        organizerId: String,
        eventId: String,
        title: String,
        description: String,
        category: String,
        venue: String,
        time: String,
        registrationLimit: Int,
        coordinates: Pair<Double, Double>?,
        newBannerUri: Uri?
    ) {
        requireOrganizer(organizerId)
        val existing = fetchEvent(eventId, organizerId)
            ?: throw IllegalStateException("This event no longer exists or isn't yours to edit.")

        val updates = mutableMapOf<String, Any>(
            "title" to title,
            "description" to description,
            "category" to category,
            "venue" to venue,
            "time" to time,
            "dateLabel" to time,
            "registrationLimit" to registrationLimit,
            "capacity" to registrationLimit,
            "approvalStatus" to EventApproval.PENDING,
            "reviewedBy" to FieldValue.delete(),
            "reviewedAt" to FieldValue.delete(),
            "updatedAt" to Date(),
            // Clearing both fields in the form removes the map pin.
            "latitude" to (coordinates?.first ?: FieldValue.delete()),
            "longitude" to (coordinates?.second ?: FieldValue.delete())
        )
        if (newBannerUri != null) {
            val bannerUrl = uploadImage(newBannerUri, "event_banners/${existing.eventId}.jpg")
            updates["bannerUrl"] = bannerUrl
            updates["imageUrl"] = bannerUrl
        }

        db.collection("events").document(existing.eventId).update(updates).await()
    }

    suspend fun fetchOrganizerEvents(
        organizerId: String
    ): List<EventModel> {
        val snapshot = db.collection("events")
            .whereEqualTo("organizerId", organizerId)
            .get()
            .await()

        return snapshot.documents
            .mapNotNull { it.toEvent() }
            .sortedByDescending { it.createdAt }
    }

    /**
     * Registration and "present" counts per event, from the registrations and attendance
     * collections. events.registeredCount can't be used: students can't write events,
     * so it never moves off 0. whereIn takes at most 30 values, hence the chunks.
     */
    suspend fun fetchEventStats(eventIds: List<String>): Map<String, OrganizerEventStats> {
        val ids = eventIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return emptyMap()

        val registered = mutableMapOf<String, Int>()
        val present = mutableMapOf<String, Int>()

        ids.chunked(30).forEach { chunk ->
            db.collection("registrations").whereIn("eventId", chunk).get().await()
                .documents.forEach { doc ->
                    val eventId = doc.text("eventId") ?: return@forEach
                    registered[eventId] = (registered[eventId] ?: 0) + 1
                }
            db.collection("attendance").whereIn("eventId", chunk).get().await()
                .documents.forEach { doc ->
                    val eventId = doc.text("eventId") ?: return@forEach
                    if (doc.text("status").equals("present", ignoreCase = true)) {
                        present[eventId] = (present[eventId] ?: 0) + 1
                    }
                }
        }

        return ids.associateWith { OrganizerEventStats(registered[it] ?: 0, present[it] ?: 0) }
    }

    /**
     * Registrations are written by the Student module (FirestoreManager), which keys the
     * student as `studentUid`, so that is read when `studentId` is absent. Without it every
     * registration had a blank studentId, and attendance/certificates keyed off "".
     */
    suspend fun fetchRegistrations(
        eventId: String
    ): List<RegistrationModel> {
        val snapshot = db.collection("registrations")
            .whereEqualTo("eventId", eventId)
            .get()
            .await()

        return snapshot.documents.map { doc ->
            RegistrationModel(
                registrationId = doc.text("registrationId") ?: doc.id,
                eventId = doc.text("eventId") ?: eventId,
                studentId = doc.text("studentId") ?: doc.text("studentUid") ?: "",
                studentName = doc.text("studentName") ?: "",
                status = doc.text("status") ?: "registered"
            )
        }.filter { it.studentId.isNotBlank() }
    }

    suspend fun fetchAttendance(
        eventId: String
    ): List<AttendanceModel> {
        val snapshot = db.collection("attendance")
            .whereEqualTo("eventId", eventId)
            .get()
            .await()

        return snapshot.documents.mapNotNull {
            runCatching { it.toObject(AttendanceModel::class.java) }.getOrNull()
        }
    }

    suspend fun markAttendance(
        eventId: String,
        studentId: String,
        status: String,
        markedBy: String
    ) {
        val attendanceId = "${eventId}_$studentId"

        db.collection("attendance")
            .document(attendanceId)
            .set(
                AttendanceModel(
                    attendanceId = attendanceId,
                    eventId = eventId,
                    studentId = studentId,
                    status = status,
                    markedBy = markedBy
                )
            )
            .await()
    }

    suspend fun fetchCertificates(
        eventId: String
    ): List<CertificateModel> {
        val snapshot = db.collection("certificates")
            .whereEqualTo("eventId", eventId)
            .get()
            .await()

        return snapshot.documents.mapNotNull {
            runCatching { it.toObject(CertificateModel::class.java) }.getOrNull()
        }
    }

    suspend fun issueCertificate(
        eventId: String,
        studentId: String,
        issuedBy: String
    ) {
        val certificateId = "${eventId}_$studentId"

        db.collection("certificates")
            .document(certificateId)
            .set(
                CertificateModel(
                    certificateId = certificateId,
                    eventId = eventId,
                    studentId = studentId,
                    issuedAt = Date(),
                    issuedBy = issuedBy
                )
            )
            .await()
    }

    suspend fun addPostEventMedia(
        eventId: String,
        mediaUri: Uri,
        caption: String
    ) {
        val url = uploadImage(mediaUri, "event_media/$eventId/${UUID.randomUUID()}.jpg")

        db.collection("events")
            .document(eventId)
            .update(
                "postEventMediaUrl", url,
                "postEventCaption", caption
            )
            .await()
    }

    /** An event's comment thread, where students post (FirestoreManager.addComment). */
    private fun commentsOf(eventId: String) =
        db.collection("events").document(eventId).collection("comments")

    suspend fun fetchComments(
        eventId: String
    ): List<CommentModel> {
        if (eventId.isBlank()) return emptyList()
        val snapshot = commentsOf(eventId)
            .get()
            .await()

        // Oldest first by `postedAt`, the order students see the thread in
        // (FirestoreManager.getComments); this list used to come back in document-ID order.
        return snapshot.documents
            .sortedBy { it.longOrNull("postedAt") ?: 0L }
            .map { doc ->
                CommentModel(
                    // The document ID is the comment's identity; removal requests target it.
                    commentId = doc.id,
                    eventId = eventId,
                    text = doc.text("text") ?: "",
                    removalStatus = doc.text("removalStatus")
                )
            }
    }

    /**
     * Status of this organizer's removal requests for one event, by comment ID. Queried
     * by organizerId (which the rules can check against the signed-in user) and filtered
     * here. This is the source of truth for the Reviews tab: the "pending" mirror on
     * the comment itself is only written when the rules allow organizers to update it.
     */
    suspend fun fetchRemovalStatuses(eventId: String, organizerId: String): Map<String, String> {
        val snapshot = db.collection("comment_removal_requests")
            .whereEqualTo("organizerId", organizerId)
            .get()
            .await()

        return snapshot.documents
            .filter { it.text("eventId") == eventId }
            .mapNotNull { doc ->
                val commentId = doc.text("commentId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                commentId to (doc.text("status") ?: "pending")
            }
            .toMap()
    }

    suspend fun fetchReviews(
        eventId: String
    ): List<ReviewModel> {
        val snapshot = db.collection("reviews")
            .whereEqualTo("eventId", eventId)
            .get()
            .await()

        // The document ID is the review's identity, as for every other record here;
        // `reviewId` was left blank unless the writer happened to copy it into a field.
        return snapshot.documents.mapNotNull { doc ->
            runCatching { doc.toObject(ReviewModel::class.java) }.getOrNull()?.copy(reviewId = doc.id)
        }
    }

    /**
     * Files a request for the Teacher/Admin role to review (TeacherRepository). The ID is
     * derived from the comment, so asking twice updates one request instead of queueing
     * duplicates.
     */
    suspend fun requestCommentRemoval(
        eventId: String,
        commentId: String,
        organizerId: String
    ) {
        val requestId = "${eventId}_$commentId"

        db.collection("comment_removal_requests")
            .document(requestId)
            .set(
                mapOf(
                    "requestId" to requestId,
                    "commentId" to commentId,
                    "eventId" to eventId,
                    "organizerId" to organizerId,
                    "status" to "pending",
                    "createdAt" to Date()
                )
            )
            .await()

        // Mirrors the status onto the comment so the Reviews tab shows it as pending.
        // The request above is what the Teacher/Admin acts on, so a comment the rules
        // won't let an organizer update must not fail the request itself.
        runCatching {
            commentsOf(eventId).document(commentId)
                .update("removalStatus", "pending")
                .await()
        }
    }
}
