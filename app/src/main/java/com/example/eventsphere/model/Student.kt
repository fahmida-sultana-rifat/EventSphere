package com.eventsphere.app.model

/**
 * Represents a Student user profile stored in Firestore under the "students" collection.
 * Document ID = Firebase Auth UID. The document also holds the `savedEventIds` array,
 * read separately by FirestoreManager, which maps profiles field by field (toStudent).
 *
 * Timestamps are epoch milliseconds (Long), as they have always been stored for
 * students, unlike the Firestore Timestamps the Organizer and Teacher/Admin modules
 * write. They are left as Long so existing student documents keep deserializing.
 */
data class Student(
    val uid: String = "",
    val fullName: String = "",
    val universityId: String = "",   // University ID / Roll Number
    val email: String = "",
    val role: String = UserRole.STUDENT.firestoreValue,
    val university: String = "",
    // "light" or "dark", student-controlled. The default must match ThemePreferenceManager's
    // local default, otherwise the app visibly flips theme when the profile syncs after login.
    val themePreference: String = "dark",
    val createdAt: Long = System.currentTimeMillis(),
    val lastLoginAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "fullName" to fullName,
        "universityId" to universityId,
        "email" to email,
        "role" to role,
        "university" to university,
        "themePreference" to themePreference,
        "createdAt" to createdAt,
        "lastLoginAt" to lastLoginAt
    )
}

/** A comment posted in an event's thread. Stored at events/{eventId}/comments/{commentId}. */
data class EventComment(
    val commentId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val text: String = "",
    val postedAt: Long = System.currentTimeMillis()
)
