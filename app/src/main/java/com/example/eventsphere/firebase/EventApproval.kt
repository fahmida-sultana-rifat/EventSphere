package com.eventsphere.app.firebase

import com.google.firebase.firestore.DocumentSnapshot

/**
 * The one rule every module uses to read an event's approval status, so Students,
 * Organizers and Teacher/Admin always agree on whether an event is live.
 *
 * `approvalStatus` is the field every module writes. The original Teacher/Admin
 * module used `status`, which is read as a fallback. An event with neither predates
 * the approval workflow and counts as approved: students have always seen those, and
 * the Teacher/Admin panel used to list them as "pending" (EventModel's default) while
 * they were already live.
 */
object EventApproval {
    const val PENDING = "pending"
    const val APPROVED = "approved"
    const val REJECTED = "rejected"

    fun of(doc: DocumentSnapshot): String {
        val raw = doc.text("approvalStatus")?.trim()?.takeIf { it.isNotEmpty() }
            ?: doc.text("status")?.trim()?.takeIf { it.isNotEmpty() }
        return raw?.lowercase() ?: APPROVED
    }
}
