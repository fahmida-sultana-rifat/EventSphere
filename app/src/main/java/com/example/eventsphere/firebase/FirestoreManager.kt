package com.eventsphere.app.firebase

import com.eventsphere.app.model.EventComment
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.ReviewModel
import com.eventsphere.app.model.Student
import com.eventsphere.app.model.UpcomingEvent
import com.eventsphere.app.model.UserRole
import com.eventsphere.app.model.parseEventDateMillis
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Calendar

/**
 * Wraps Cloud Firestore access for the Student module.
 * Collections used:
 *   - students               : one document per student, ID = Firebase Auth UID
 *                               (has a `savedEventIds` array field for bookmarks)
 *   - events                 : read-only from the student side (Organizer module writes these)
 *   - events/{id}/comments   : event thread comments, students can create their own
 *   - registrations          : one doc per student-event registration
 *
 * The document ID is treated as the authoritative event ID everywhere. The `eventId`
 * *field* is only a convenience mirror, so every read uses the document ID — otherwise
 * a missing or mismatched field made saving, opening, and registering for an event key
 * off the wrong value.
 *
 * Listings (featured, upcoming, Explore) only show events a Teacher/Admin has approved,
 * plus older events that have no approval status at all.
 */
class FirestoreManager {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val studentsRef = db.collection("students")
    private val eventsRef = db.collection("events")
    private val universityIdsRef = db.collection("universityIds")

    // ---------- Profile ----------

    suspend fun createStudentProfile(student: Student) {
        // savedEventIds is seeded here so the bookmark array always exists on the profile.
        studentsRef.document(student.uid)
            .set(student.toMap() + ("savedEventIds" to emptyList<String>()))
            .await()
    }

    suspend fun getStudentProfile(uid: String): Student? {
        val snapshot = studentsRef.document(uid).get().await()
        return if (snapshot.exists()) snapshot.toStudent() else null
    }

    /**
     * Read field by field rather than with toObject, which throws on any mistyped field
     * (a date saved as a Timestamp instead of millis, say) and so failed the dashboard,
     * the profile, registration and commenting for that student. The document ID is
     * the student's UID.
     */
    private fun DocumentSnapshot.toStudent(): Student {
        fun millis(field: String): Long =
            longOrNull(field) ?: timestampOrNull(field)?.toDate()?.time ?: 0L
        return Student(
            uid = id,
            fullName = text("fullName") ?: text("name").orEmpty(),
            universityId = text("universityId").orEmpty(),
            email = text("email").orEmpty(),
            role = text("role") ?: UserRole.STUDENT.firestoreValue,
            university = text("university").orEmpty(),
            themePreference = text("themePreference") ?: "dark",
            createdAt = millis("createdAt"),
            lastLoginAt = millis("lastLoginAt")
        )
    }

    suspend fun updateLastLogin(uid: String) {
        studentsRef.document(uid).update("lastLoginAt", System.currentTimeMillis()).await()
    }

    /**
     * Checks the `universityIds` index rather than querying `students`.
     *
     * Querying `students` by universityId can never work from the app: the security
     * rules only let a student read their own profile, and at registration time
     * nobody is signed in yet — so that check always failed with PERMISSION_DENIED
     * and blocked every sign-up. `universityIds` holds nothing but the claimed ID as
     * a document key, so it is safe to make its existence check publicly readable.
     */
    suspend fun isUniversityIdTaken(universityId: String): Boolean {
        val key = universityIdKey(universityId)
        if (key.isEmpty()) return false
        return universityIdsRef.document(key).get().await().exists()
    }

    /** Claims a University ID for a student, once they're authenticated. */
    suspend fun reserveUniversityId(universityId: String, uid: String) {
        val key = universityIdKey(universityId)
        if (key.isEmpty()) return
        universityIdsRef.document(key).set(
            mapOf("uid" to uid, "universityId" to universityId.trim())
        ).await()
    }

    /**
     * Document IDs can't contain "/" and shouldn't be case-sensitive here, so
     * "cs-2021/014" and "CS-2021/014" claim the same key.
     */
    private fun universityIdKey(universityId: String): String =
        universityId.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "_")

    suspend fun updateThemePreference(uid: String, theme: String) {
        studentsRef.document(uid).update("themePreference", theme).await()
    }

    // ---------- Events ----------

    /**
     * Events are read with the shared [toEventModel] (document ID as the event ID, the
     * [EventApproval] rule, and the dateLabel/time, imageUrl/bannerUrl and
     * capacity/registrationLimit aliases), exactly as the Organizer and Teacher/Admin
     * modules read them.
     */
    private fun DocumentSnapshot.toEvent(): EventModel? = toEventModel()

    /** Dashboard rows come from the same mapping, so they get the same aliases. */
    private fun DocumentSnapshot.toUpcomingEvent(): UpcomingEvent? = toEventModel()?.let {
        UpcomingEvent(
            eventId = it.eventId,
            title = it.title,
            category = it.category,
            dateLabel = it.dateLabel,
            venue = it.venue,
            imageUrl = it.imageUrl
        )
    }

    /**
     * Whether students may see this event in listings. Organizer events start "pending"
     * and only go live once a Teacher/Admin approves them; pending and rejected events
     * stay hidden. See [EventApproval] for the shared rule (events that predate the
     * approval workflow stay visible exactly as before).
     */
    private fun DocumentSnapshot.isVisibleToStudents(): Boolean =
        EventApproval.of(this) == EventApproval.APPROVED

    suspend fun getFeaturedEvent(): EventModel? {
        // A few candidates rather than limit(1), so an unapproved featured event
        // doesn't hide an approved one behind it.
        val query = eventsRef.whereEqualTo("tag", "FEATURED THIS WEEK").limit(10).get().await()
        return query.documents.filter { it.isVisibleToStudents() }.firstNotNullOfOrNull { it.toEvent() }
    }

    /**
     * Every event students may see. Approved events are queried by their status, so
     * they're all found however many events exist. The listings used to read an
     * arbitrary 50 or 100 documents (document-ID order, i.e. random for the UUIDs
     * organizers create) and filter them afterwards, so once the collection grew,
     * approved events silently went missing behind pending ones.
     *
     * Events older than the approval workflow have no status field to query on, so a
     * bounded sweep of the collection picks those up, as the listings always did.
     */
    private suspend fun fetchStudentVisibleEvents(): List<DocumentSnapshot> {
        val approved = eventsRef.whereEqualTo("approvalStatus", EventApproval.APPROVED).get().await().documents
        val legacySweep = eventsRef.limit(100).get().await().documents
            .filter { it.isVisibleToStudents() }
        return (approved + legacySweep).distinctBy { it.id }
    }

    /**
     * The student's upcoming events, soonest first. Events whose date has passed are
     * left out ("Upcoming for you" used to list last year's events too); events with a
     * date that can't be parsed stay in, last.
     *
     * `dateLabel` is a display string, so ordering it server-side would sort
     * alphabetically ("Apr" before "Jan" before "Sep") and would also silently drop
     * every event that has no dateLabel at all. Sorted client-side on the parsed date
     * instead, with unparseable labels last.
     */
    suspend fun getUpcomingEvents(): List<UpcomingEvent> {
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return fetchStudentVisibleEvents()
            .mapNotNull { it.toUpcomingEvent() }
            .map { it to parseEventDateMillis(it.dateLabel) }
            .filter { (_, millis) -> millis == null || millis >= startOfToday }
            .sortedWith(compareBy(nullsLast<Long>()) { it.second })
            .map { it.first }
            .take(20)
    }

    /** Used by the Explore tab. Firestore doesn't support free-text search natively,
     *  so this filters client-side: a contains-match on title, venue, and club for the
     *  search box (fine for a university-scale list), and a case-insensitive category
     *  match. Organizers type the category freely ("workshops", "Workshops "), and an
     *  exact server-side match hid those events here while the Dashboard's
     *  case-insensitive chips still showed them. */
    suspend fun searchEvents(category: String?, queryText: String): List<EventModel> {
        val wantedCategory = category?.trim()?.takeIf { it.isNotEmpty() && it != "All" }
        val all = fetchStudentVisibleEvents()
            .mapNotNull { it.toEvent() }
            .filter { wantedCategory == null || it.category.trim().equals(wantedCategory, ignoreCase = true) }
        val needle = queryText.trim()
        return if (needle.isBlank()) all
        else all.filter {
            it.title.contains(needle, ignoreCase = true) ||
                it.venue.contains(needle, ignoreCase = true) ||
                it.clubName.contains(needle, ignoreCase = true)
        }
    }

    /**
     * One event, if students may see it; null for a missing, pending or rejected event.
     * Listings already applied the approval rule, but opening an event by its ID didn't,
     * so an unapproved event could still be opened, registered for and commented on.
     */
    suspend fun getEventById(eventId: String): EventModel? {
        if (eventId.isBlank()) return null
        val snapshot = eventsRef.document(eventId).get().await()
        if (!snapshot.exists() || !snapshot.isVisibleToStudents()) return null
        return snapshot.toEvent()
    }

    /**
     * How many students have registered for [eventId], counted from the registrations
     * collection (what the Organizer module counts). events.registeredCount can't be
     * used: students can't write events, so it never moves off 0.
     *
     * Null when the count can't be read. firestore.rules doesn't let students read
     * other students' registrations, so the screen then shows the capacity alone
     * rather than a made-up "0 / capacity".
     */
    suspend fun countRegistrations(eventId: String): Int? = runCatching {
        db.collection("registrations").whereEqualTo("eventId", eventId)
            .count().get(AggregateSource.SERVER).await().count.toInt()
    }.getOrNull()

    /**
     * `studentUid` is the original field; `studentId`, `studentName` and `status` are the
     * fields the Organizer module's RegistrationModel reads, so organizers see who
     * registered and can mark attendance / issue certificates against the right student.
     */
    suspend fun registerStudentForEvent(uid: String, eventId: String, studentName: String = "") {
        db.collection("registrations").document("${uid}_$eventId").set(
            mapOf(
                "registrationId" to "${uid}_$eventId",
                "studentUid" to uid,
                "studentId" to uid,
                "studentName" to studentName,
                "eventId" to eventId,
                "status" to "registered",
                "registeredAt" to System.currentTimeMillis()
            )
        ).await()
    }

    suspend fun isRegisteredForEvent(uid: String, eventId: String): Boolean {
        val doc = db.collection("registrations").document("${uid}_$eventId").get().await()
        return doc.exists()
    }

    // ---------- Saved / bookmarked events ----------

    suspend fun toggleSavedEvent(uid: String, eventId: String, currentlySaved: Boolean) {
        val update = if (currentlySaved) {
            FieldValue.arrayRemove(eventId)
        } else {
            FieldValue.arrayUnion(eventId)
        }
        studentsRef.document(uid).update("savedEventIds", update).await()
    }

    /**
     * The student's bookmarks, each once. A repeated ID used to reach the Saved list
     * twice, and two rows with the same key crash a LazyColumn. IDs with a "/" can't be
     * document IDs and would make the whereIn lookup throw for every bookmark.
     */
    suspend fun getSavedEventIds(uid: String): List<String> {
        val snapshot = studentsRef.document(uid).get().await()
        val raw = snapshot.get("savedEventIds") as? List<*> ?: return emptyList()
        return raw.filterIsInstance<String>()
            .filter { it.isNotBlank() && '/' !in it }
            .distinct()
    }

    suspend fun getSavedEvents(uid: String): List<EventModel> {
        val ids = getSavedEventIds(uid)
        if (ids.isEmpty()) return emptyList()
        // whereIn accepts at most 30 values per query, so page through in chunks
        // rather than silently dropping a student's older bookmarks.
        // The same approval rule as every other student listing. Saved used to keep
        // showing an event after it was rejected, or after an edit sent it back for
        // re-approval. The bookmark itself is kept, so the event returns once approved.
        val docs = ids.chunked(30).flatMap { chunk ->
            eventsRef.whereIn(FieldPath.documentId(), chunk).get().await().documents
        }

        // Bookmarks of deleted events are dropped from the profile, so they don't sit
        // in savedEventIds forever. Best-effort: the list is correct either way.
        val deleted = ids - docs.map { it.id }.toSet()
        if (deleted.isNotEmpty()) {
            runCatching {
                studentsRef.document(uid).update("savedEventIds", FieldValue.arrayRemove(*deleted.toTypedArray())).await()
            }
        }

        val found = docs.filter { it.isVisibleToStudents() }.mapNotNull { it.toEvent() }
        // Keep the student's own bookmark order, newest last as Firestore stores it.
        val byId = found.associateBy { it.eventId }
        return ids.mapNotNull { byId[it] }
    }

    // ---------- Event thread comments ----------

    suspend fun addComment(eventId: String, comment: EventComment) {
        eventsRef.document(eventId).collection("comments").document(comment.commentId).set(
            mapOf(
                "commentId" to comment.commentId,
                "authorUid" to comment.authorUid,
                "authorName" to comment.authorName,
                "text" to comment.text,
                "postedAt" to comment.postedAt
            )
        ).await()
    }

    // ---------- Reviews ----------

    /**
     * Every review of [eventId], newest first. Read field by field (like toStudent) so
     * one malformed review can't fail the whole event page; a rating outside 1-5 is
     * skipped.
     */
    suspend fun getReviews(eventId: String): List<ReviewModel> {
        val snapshot = db.collection("reviews").whereEqualTo("eventId", eventId).get().await()
        return snapshot.documents.mapNotNull { doc ->
            val rating = doc.longOrNull("rating")?.toInt()?.takeIf { it in 1..5 } ?: return@mapNotNull null
            ReviewModel(
                reviewId = doc.id,
                eventId = eventId,
                studentUid = doc.text("studentUid").orEmpty(),
                studentName = doc.text("studentName")?.ifBlank { null } ?: "Student",
                rating = rating,
                comment = doc.text("comment").orEmpty(),
                createdAt = doc.longOrNull("createdAt") ?: 0L,
                updatedAt = doc.longOrNull("updatedAt") ?: 0L
            )
        }.sortedByDescending { it.updatedAt }
    }

    /**
     * Creates or replaces the student's review. The ID "{uid}_{eventId}" is the same as
     * their registration's, which is how firestore.rules checks they registered, and it
     * keeps one review per student per event. [createdAt] is the existing review's, so an
     * edit keeps its original date.
     */
    suspend fun saveReview(
        uid: String,
        eventId: String,
        studentName: String,
        rating: Int,
        comment: String,
        createdAt: Long?
    ) {
        val now = System.currentTimeMillis()
        val reviewId = "${uid}_$eventId"
        db.collection("reviews").document(reviewId).set(
            mapOf(
                "reviewId" to reviewId,
                "eventId" to eventId,
                "studentUid" to uid,
                "studentName" to studentName,
                "rating" to rating,
                "comment" to comment,
                "createdAt" to (createdAt ?: now),
                "updatedAt" to now
            )
        ).await()
    }

    suspend fun getComments(eventId: String): List<EventComment> {
        val snapshot = eventsRef.document(eventId).collection("comments")
            .orderBy("postedAt").limit(100).get().await()
        return snapshot.documents.mapNotNull { doc ->
            // A comment without text has nothing to show; skip it rather than an empty row.
            val text = doc.text("text")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            EventComment(
                // The document ID is the comment's identity (addComment writes it as the
                // ID, and removal requests target it). The thread's LazyColumn keys rows
                // by it, so a repeated `commentId` field would crash the screen.
                commentId = doc.id,
                authorUid = doc.text("authorUid").orEmpty(),
                authorName = doc.text("authorName")?.ifBlank { null } ?: "Student",
                text = text,
                postedAt = doc.longOrNull("postedAt") ?: 0L
            )
        }
    }
}
