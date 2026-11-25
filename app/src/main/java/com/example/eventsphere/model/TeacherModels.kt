package com.eventsphere.app.model

/**
 * Models for the Teacher/Admin module. Events reuse [EventModel]; these cover the
 * documents only the Teacher/Admin panel works with.
 */

/**
 * A Teacher/Admin account, read from users/{uid}. Teacher/Admin is a single role
 * (UserRole.TEACHER_ADMIN, users.role == "admin_teacher", or the legacy "teacher"/"admin");
 * every account with it has the same access.
 */
data class TeacherProfile(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = ""
)

/** A document in the "clubs" collection, managed by the Teacher/Admin role. */
data class ClubModel(
    val clubId: String = "",
    val name: String = "",
    val description: String = "",
    val organizerId: String = "",
    val organizerName: String = ""
)

/**
 * An Organizer account as the Teacher panel shows it. Organizers keep their club in
 * club_members/{uid} (see OrganizerRepository), so [clubName] falls back to that.
 *
 * [clubId] is blank until a Teacher/Admin assigns a real club; [requestedClubName] is
 * the club the organizer asked for at registration, shown while they're unassigned.
 */
data class OrganizerAccount(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val clubId: String = "",
    val clubName: String = "",
    val requestedClubName: String = "",
    val teacherCode: String = ""
)

/**
 * A document in "comment_removal_requests" (written by OrganizerRepository), with the
 * comment text and requester name looked up so the reviewer can see what they're approving.
 */
data class CommentRemovalRequest(
    val requestId: String = "",
    val eventId: String = "",
    val commentId: String = "",
    val organizerId: String = "",
    val status: String = "pending",
    val commentText: String = "",
    val requestedBy: String = "",
    val reason: String = ""
)

/** Counts shown on the Teacher dashboard and Reports page. */
data class TeacherStats(
    val totalUsers: Int = 0,
    val students: Int = 0,
    val organizers: Int = 0,
    val teachers: Int = 0,
    val clubs: Int = 0,
    val totalEvents: Int = 0,
    val pendingEvents: Int = 0,
    val approvedEvents: Int = 0,
    val rejectedEvents: Int = 0
)
