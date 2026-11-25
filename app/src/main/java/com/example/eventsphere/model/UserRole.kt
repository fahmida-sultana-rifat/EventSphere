package com.eventsphere.app.model

/**
 * The app's three roles, and the only place their Firestore values are defined.
 *
 * Teacher and Admin are ONE role ([TEACHER_ADMIN]) with one login and one portal;
 * there is no separate Teacher or Admin role anywhere in the app.
 *
 * Where each role is stored:
 *   - [STUDENT]       : students/{uid} (role "student"), written by FirestoreManager
 *   - [ORGANIZER]     : users/{uid}.role == "organizer", written by OrganizerRepository
 *   - [TEACHER_ADMIN] : users/{uid}.role == "admin_teacher", issued by the university
 *                       (the value the original Teacher/Admin module used, kept so
 *                       existing accounts keep working)
 *
 * [legacyValues] are older spellings still found on existing documents. They are read
 * as the same role but never written: the original Teacher/Admin module let "teacher"
 * and "admin" accounts into its one panel, so those accounts must not be locked out.
 */
enum class UserRole(
    val firestoreValue: String,
    val displayName: String,
    val legacyValues: List<String> = emptyList()
) {
    STUDENT("student", "Student"),
    ORGANIZER("organizer", "Organizer"),
    TEACHER_ADMIN("admin_teacher", "Teacher/Admin", legacyValues = listOf("teacher", "admin"));

    /** Every value that means this role on a stored document, for queries. */
    val storedValues: List<String> get() = listOf(firestoreValue) + legacyValues

    companion object {
        fun fromFirestore(value: String?): UserRole? {
            val cleaned = value?.trim() ?: return null
            return entries.firstOrNull { role ->
                role.storedValues.any { it.equals(cleaned, ignoreCase = true) }
            }
        }
    }
}
