package com.eventsphere.app.model

import java.util.Date

/**
 * The signed-in organizer, read from users/{uid} and club_members/{uid}. Fields are
 * blank when missing; screens pick their own display fallbacks, so a placeholder like
 * "Club Workspace" is never written into an event as if it were the real club name.
 */
data class OrganizerProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val clubId: String = "",
    val clubName: String = "",
    val teacherCode: String = ""
)

/** Live counts for one event, read from registrations and attendance. */
data class OrganizerEventStats(
    val registered: Int = 0,
    val present: Int = 0
)

data class RegistrationModel(
    val registrationId: String = "",
    val eventId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val status: String = "registered"
)

data class AttendanceModel(
    val attendanceId: String = "",
    val eventId: String = "",
    val studentId: String = "",
    val status: String = "absent",
    val markedBy: String = ""
)

data class CertificateModel(
    val certificateId: String = "",
    val eventId: String = "",
    val studentId: String = "",
    val issuedAt: Date = Date(),
    val issuedBy: String = ""
)

data class CommentModel(
    val commentId: String = "",
    val eventId: String = "",
    val text: String = "",
    val removalStatus: String? = null
)

/**
 * A student's rating (1-5) and optional comment for an event, at reviews/{uid}_{eventId}
 * (one per student per event, editable). Written by the Student portal
 * (FirestoreManager.saveReview), read by the event page and the Organizer Reviews tab.
 * Timestamps are epoch milliseconds, as for the student's other records.
 */
data class ReviewModel(
    val reviewId: String = "",
    val eventId: String = "",
    val studentUid: String = "",
    val studentName: String = "",
    val rating: Int = 0,
    val comment: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)
