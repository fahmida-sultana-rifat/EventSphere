package com.eventsphere.app.firebase

import com.eventsphere.app.model.ClubModel
import com.eventsphere.app.model.CommentRemovalRequest
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.OrganizerAccount
import com.eventsphere.app.model.TeacherProfile
import com.eventsphere.app.model.TeacherStats
import com.eventsphere.app.model.UserRole
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Firestore access for the Teacher/Admin module.
 *
 * Works on the same documents the Student and Organizer modules write:
 *   - users                     : role UserRole.TEACHER_ADMIN marks a Teacher/Admin account;
 *                                 UserRole.ORGANIZER docs are written by OrganizerRepository
 *   - club_members              : an organizer's club, read by OrganizerRepository
 *   - clubs                     : managed here
 *   - events                    : approval lives in the `approvalStatus` field
 *   - events/{id}/comments      : where students post comments (FirestoreManager)
 *   - comment_removal_requests  : written by OrganizerRepository, reviewed here
 *   - students                  : student profiles (FirestoreManager), counted for reports
 *
 * Teacher/Admin is one role: every account with it has the same campus-wide access.
 * Sign-in and the role check live in FirebaseAuthManager.loginAs, shared by all roles.
 */
class TeacherRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    fun currentUid(): String? {
        return auth.currentUser?.uid
    }

    // --- Profile ---

    /** Returns null when users/{uid} is missing or its role isn't [UserRole.TEACHER_ADMIN]. */
    suspend fun fetchTeacherProfile(uid: String): TeacherProfile? {
        val doc = db.collection("users").document(uid).get().await()
        val role = UserRole.fromFirestore(doc.text("role"))
        if (role != UserRole.TEACHER_ADMIN) return null

        return TeacherProfile(
            uid = uid,
            name = doc.text("name") ?: doc.text("fullName") ?: "",
            email = doc.text("email") ?: auth.currentUser?.email ?: "",
            role = role.firestoreValue
        )
    }

    // --- Events ---

    /**
     * The shared event mapping (firebase/EventDocuments.kt): the document ID as the event
     * ID and the [EventApproval] rule, so this panel agrees with what students see.
     */
    private fun DocumentSnapshot.toEvent(): EventModel? = toEventModel()

    suspend fun fetchEvents(): List<EventModel> {
        return db.collection("events").get().await().documents.mapNotNull { it.toEvent() }
    }

    /** Events waiting for review, newest submission first. */
    suspend fun fetchPendingEvents(): List<EventModel> {
        return fetchEvents()
            .filter { it.approvalStatus == EventApproval.PENDING }
            .sortedByDescending { it.createdAt }
    }

    /** [status] is "approved" or "rejected". */
    suspend fun updateEventApprovalStatus(teacher: TeacherProfile, eventId: String, status: String) {
        db.collection("events").document(eventId).update(
            mapOf(
                "approvalStatus" to status,
                "reviewedBy" to teacher.uid,
                "reviewedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Clubs ---

    /**
     * Club documents created by the original Teacher module used either `name` or
     * `clubName`, so both are read.
     */
    private fun DocumentSnapshot.toClub(): ClubModel = ClubModel(
        clubId = id,
        name = text("name") ?: text("clubName") ?: "",
        description = text("description") ?: "",
        organizerId = text("organizerId") ?: "",
        organizerName = text("organizerName") ?: ""
    )

    /**
     * Live club list, newest first. Sorted here rather than with orderBy, which would
     * silently drop any club without a createdAt field.
     */
    fun listenToClubs(
        onChange: (List<ClubModel>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        return db.collection("clubs").addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            val docs = snapshot?.documents ?: emptyList()
            val newestFirst = docs.sortedByDescending { it.timestampOrNull("createdAt") ?: Timestamp(0, 0) }
            onChange(newestFirst.map { it.toClub() })
        }
    }

    suspend fun addClub(name: String, description: String, createdBy: String) {
        db.collection("clubs")
            .add(
                mapOf(
                    "name" to name,
                    "description" to description,
                    "organizerId" to "",
                    "organizerName" to "",
                    "createdBy" to createdBy,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    /**
     * Renames a club. The name is also copied onto the assigned organizer's users and
     * club_members documents (which the Organizer dashboard reads) and onto the club's
     * events (which students see). Those copies used to keep the old name forever.
     */
    suspend fun updateClub(clubId: String, name: String, description: String) {
        val clubRef = db.collection("clubs").document(clubId)
        val oldName = runCatching { clubRef.get().await().toClub().name }.getOrNull()

        clubRef.update(
            mapOf(
                "name" to name,
                "description" to description
            )
        ).await()

        // Best-effort: the club itself is renamed either way, and the Teacher/Admin panel
        // reads names from the club, so a failed copy mustn't report the rename as failed.
        if (oldName != name) {
            runCatching { copyClubAssignment(clubId, mapOf("clubName" to name), includeEvents = true) }
        }
    }

    /**
     * Deletes a club and clears it from its organizers' users and club_members documents,
     * so they show as unassigned instead of pointing at a club that no longer exists.
     * Their events keep the club name they were published under.
     */
    suspend fun deleteClub(clubId: String) {
        db.collection("clubs").document(clubId).delete().await()
        runCatching {
            copyClubAssignment(clubId, mapOf("clubId" to "", "clubName" to ""), includeEvents = false)
        }
    }

    /**
     * Applies [fields] to every document that records [clubId] as its club: organizers'
     * users and club_members documents, and optionally the club's events. Committed in
     * batches under Firestore's 500-write limit.
     */
    private suspend fun copyClubAssignment(clubId: String, fields: Map<String, Any>, includeEvents: Boolean) {
        val collections = buildList {
            add("users")
            add("club_members")
            if (includeEvents) add("events")
        }
        val refs = collections.flatMap { collection ->
            db.collection(collection).whereEqualTo("clubId", clubId).get().await().documents.map { it.reference }
        }
        refs.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.update(it, fields) }
            batch.commit().await()
        }
    }

    // --- Organizers ---

    /**
     * Every organizer account with its club. A stored `clubId` only counts as an
     * assignment when it is a real `clubs` document: organizers registered before the
     * clubId fix got a random ID that matches no club, and those used to show as
     * assigned (with the club they had only requested). The club's current name comes
     * from `clubs`, so a rename shows here straight away.
     */
    suspend fun fetchOrganizers(): List<OrganizerAccount> {
        val query = db.collection("users").whereIn("role", UserRole.ORGANIZER.storedValues)

        // Null when clubs can't be read; stored assignments are then trusted as before.
        val clubNames: Map<String, String>? = runCatching {
            db.collection("clubs").get().await().documents.associate { it.id to it.toClub().name }
        }.getOrNull()

        return query.get().await().documents.map { userDoc ->
            // Organizers registered through OrganizerRepository keep their club in
            // club_members, not on the users document.
            val membership = runCatching {
                db.collection("club_members").document(userDoc.id).get().await()
            }.getOrNull()

            val storedClubId = userDoc.text("clubId").orEmpty()
                .ifBlank { membership?.text("clubId").orEmpty() }
            val clubId = storedClubId.takeIf { clubNames == null || it in clubNames }.orEmpty()

            val clubName = if (clubId.isBlank()) "" else {
                clubNames?.get(clubId)?.ifBlank { null }
                    ?: userDoc.text("clubName")?.ifBlank { null }
                    ?: membership?.text("clubName").orEmpty()
            }

            OrganizerAccount(
                uid = userDoc.id,
                name = userDoc.text("name")?.ifBlank { null } ?: userDoc.text("fullName").orEmpty(),
                email = userDoc.text("email").orEmpty(),
                clubId = clubId,
                clubName = clubName,
                // Older assignments overwrote the request with the assigned club's name,
                // so it's only meaningful while the organizer is unassigned.
                requestedClubName = if (clubId.isBlank()) membership?.text("requestedClubName").orEmpty() else "",
                teacherCode = userDoc.text("teacherCode")?.ifBlank { null }
                    ?: membership?.text("teacherCode").orEmpty()
            )
        }
    }

    /**
     * Links an organizer to a club. club_members is updated too, because that is where
     * OrganizerRepository.fetchOrganizerProfile reads the organizer's clubId and name,
     * so the assignment shows on the Organizer dashboard and on events they create next.
     */
    suspend fun assignOrganizerToClub(organizer: OrganizerAccount, club: ClubModel) {
        // Moving an organizer to another club used to leave the old club still naming
        // them as its organizer, so two clubs claimed the same person.
        val previousClubId = organizer.clubId.takeIf { it.isNotBlank() && it != club.clubId }
        val previousClubStillNamesThem = previousClubId != null && runCatching {
            db.collection("clubs").document(previousClubId).get().await()
                .let { it.exists() && it.text("organizerId") == organizer.uid }
        }.getOrDefault(false)

        val batch = db.batch()

        if (previousClubStillNamesThem) {
            batch.update(
                db.collection("clubs").document(previousClubId),
                mapOf("organizerId" to "", "organizerName" to "")
            )
        }

        batch.update(
            db.collection("users").document(organizer.uid),
            mapOf(
                "clubId" to club.clubId,
                "clubName" to club.name
            )
        )

        // The assigned club goes in `clubName`, which OrganizerRepository reads first.
        // `requestedClubName` stays what the organizer asked for at registration
        // (assignments used to overwrite it with the assigned club's name).
        batch.set(
            db.collection("club_members").document(organizer.uid),
            mapOf(
                "userId" to organizer.uid,
                "clubId" to club.clubId,
                "clubName" to club.name,
                "role" to UserRole.ORGANIZER.firestoreValue
            ),
            SetOptions.merge()
        )

        batch.update(
            db.collection("clubs").document(club.clubId),
            mapOf(
                "organizerId" to organizer.uid,
                "organizerName" to organizer.name.ifBlank { organizer.email }
            )
        )

        batch.commit().await()
    }

    // --- Comment removal ---

    suspend fun fetchPendingCommentRemovalRequests(): List<CommentRemovalRequest> {
        val requests = db.collection("comment_removal_requests")
            .whereEqualTo("status", "pending")
            .get()
            .await()
            .documents

        val organizerNames = mutableMapOf<String, String>()

        return requests.map { doc ->
            val eventId = doc.text("eventId") ?: ""
            val commentId = doc.text("commentId") ?: ""
            val organizerId = doc.text("organizerId") ?: ""

            // Students post comments to events/{eventId}/comments (FirestoreManager).
            val commentText = if (eventId.isNotBlank() && commentId.isNotBlank()) {
                runCatching {
                    db.collection("events").document(eventId)
                        .collection("comments").document(commentId)
                        .get().await().text("text")
                }.getOrNull()
            } else null

            val requestedBy = doc.text("requestedBy")
                ?: organizerNames.getOrPut(organizerId) {
                    if (organizerId.isBlank()) ""
                    else runCatching {
                        db.collection("users").document(organizerId).get().await().text("name")
                    }.getOrNull() ?: ""
                }

            CommentRemovalRequest(
                requestId = doc.id,
                eventId = eventId,
                commentId = commentId,
                organizerId = organizerId,
                status = doc.text("status") ?: "pending",
                commentText = commentText ?: doc.text("commentText") ?: doc.text("comment") ?: "",
                requestedBy = requestedBy,
                reason = doc.text("reason") ?: ""
            )
        }
    }

    /** Deletes the comment from its event thread and marks the request approved, together. */
    suspend fun approveCommentRemoval(teacher: TeacherProfile, request: CommentRemovalRequest) {
        val batch = db.batch()

        if (request.eventId.isNotBlank() && request.commentId.isNotBlank()) {
            batch.delete(
                db.collection("events").document(request.eventId)
                    .collection("comments").document(request.commentId)
            )
        }

        batch.update(
            db.collection("comment_removal_requests").document(request.requestId),
            mapOf(
                "status" to "approved",
                "reviewedBy" to teacher.uid,
                "reviewedAt" to FieldValue.serverTimestamp()
            )
        )

        batch.commit().await()
    }

    suspend fun rejectCommentRemoval(teacher: TeacherProfile, request: CommentRemovalRequest) {
        db.collection("comment_removal_requests")
            .document(request.requestId)
            .update(
                mapOf(
                    "status" to "rejected",
                    "reviewedBy" to teacher.uid,
                    "reviewedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()

        // The organizer's request marked the comment "pending"; clear that so it
        // doesn't stay pending forever. The request's own status is what matters.
        if (request.eventId.isNotBlank() && request.commentId.isNotBlank()) {
            runCatching {
                db.collection("events").document(request.eventId)
                    .collection("comments").document(request.commentId)
                    .update("removalStatus", "rejected")
                    .await()
            }
        }
    }

    // --- Reports ---

    /** Server-side count; 0 when the query isn't allowed or fails, as before. */
    private suspend fun count(query: Query): Int {
        return runCatching {
            query.count().get(AggregateSource.SERVER).await().count.toInt()
        }.getOrDefault(0)
    }

    suspend fun fetchStats(): TeacherStats {
        val users = db.collection("users")

        val events = runCatching { fetchEvents() }.getOrDefault(emptyList())
        fun eventsWith(status: String) = events.count { it.approvalStatus == status }

        // Students live in their own collection (FirestoreManager), not in users.
        val students = count(db.collection("students"))
        val usersCount = count(users)

        return TeacherStats(
            totalUsers = usersCount + students,
            students = students,
            organizers = count(users.whereIn("role", UserRole.ORGANIZER.storedValues)),
            // Includes accounts stored with the legacy "teacher"/"admin" values.
            teachers = count(users.whereIn("role", UserRole.TEACHER_ADMIN.storedValues)),
            clubs = count(db.collection("clubs")),
            totalEvents = events.size,
            pendingEvents = eventsWith(EventApproval.PENDING),
            approvedEvents = eventsWith(EventApproval.APPROVED),
            rejectedEvents = eventsWith(EventApproval.REJECTED)
        )
    }
}
