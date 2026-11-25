package com.eventsphere.app.model

import com.google.firebase.firestore.IgnoreExtraProperties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Represents an Event document in the "events" collection, shared by all three roles.
 * Read it with FirestoreManager/OrganizerRepository/TeacherRepository, which all go
 * through firebase/EventDocuments.kt's toEventModel().
 *
 * Event documents also carry fields no screen reads (reviewedBy, reviewedAt, updatedAt,
 * the legacy `status`), which are ignored instead of logged on every read.
 */
@IgnoreExtraProperties
data class EventModel(
    val eventId: String = "",
    val clubId: String = "",
    val organizerId: String = "",
    val title: String = "",
    val category: String = "",       // e.g. Workshops, Sports, Culture, Career
    val tag: String = "",            // e.g. "TECH TALK", "FEATURED THIS WEEK"
    val dateLabel: String = "",      // e.g. "Aug 28, 2026 - 10:00 AM"
    val time: String = "",           // Alias for dateLabel
    val venue: String = "",
    val imageUrl: String = "",
    val bannerUrl: String = "",      // Alias for imageUrl
    val registeredCount: Int = 0,
    val capacity: Int = 0,
    val registrationLimit: Int = 0,  // Alias for capacity
    val clubName: String = "",
    val clubHandle: String = "",
    val rating: Double = 0.0,
    val reviewCount: Int = 0,
    val description: String = "",
    val approvalStatus: String = "pending", // "pending", "approved", "rejected"
    val teacherCode: String = "",           // The Unique Teacher ID under whose control this event falls
    val postEventCaption: String = "",
    val postEventMediaUrl: String = "",
    // Optional map pin for the venue, set by the organizer. Null when not given.
    val latitude: Double? = null,
    val longitude: Double? = null,
    // Null when the document has none. It used to default to "now" at read time, so an
    // older event without the field sorted as the newest one in every list.
    val createdAt: Date? = null
) {
    constructor() : this(eventId = "")
}

/**
 * A lightweight "upcoming for you" card item shown on the Student dashboard.
 * `category` mirrors the event's category so the dashboard's category chips can
 * actually filter the list.
 */
data class UpcomingEvent(
    val eventId: String = "",
    val title: String = "",
    val category: String = "",
    val dateLabel: String = "",
    val venue: String = "",
    val imageUrl: String = "",
    val saved: Boolean = false
)

/**
 * `dateLabel` is a human-readable display string, so it can't be ordered by
 * Firestore (an alphabetical sort would put "Aug" before "Jan" before "Sep").
 * These are the formats the Organizer module is expected to write; anything we
 * can't parse sorts last instead of being dropped.
 */
private val DATE_LABEL_PATTERNS = listOf(
    "MMM d, yyyy - h:mm a",
    "MMM d, yyyy h:mm a",
    "MMMM d, yyyy - h:mm a",
    "MMM d, yyyy",
    "MMMM d, yyyy",
    "yyyy-MM-dd'T'HH:mm",
    "yyyy-MM-dd HH:mm",
    "yyyy-MM-dd"
)

/** Best-effort parse of a display date label. Returns null when no pattern matches. */
fun parseEventDateMillis(dateLabel: String): Long? {
    val cleaned = dateLabel.trim()
    if (cleaned.isEmpty()) return null
    for (pattern in DATE_LABEL_PATTERNS) {
        val millis = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(cleaned)?.time
        }.getOrNull()
        if (millis != null) return millis
    }
    return null
}

/**
 * The organizer's optional map pin, from the form's two text fields. Returns null when
 * both are empty, the (latitude, longitude) pair when both are valid, and throws
 * IllegalArgumentException with a message for the form otherwise.
 */
fun parseEventCoordinates(latitude: String, longitude: String): Pair<Double, Double>? {
    val lat = latitude.trim()
    val lng = longitude.trim()
    if (lat.isEmpty() && lng.isEmpty()) return null
    require(lat.isNotEmpty() && lng.isNotEmpty()) { "Enter both latitude and longitude, or leave both empty" }
    val parsedLat = lat.toDoubleOrNull()
    val parsedLng = lng.toDoubleOrNull()
    require(parsedLat != null && parsedLat in -90.0..90.0) { "Latitude must be a number between -90 and 90" }
    require(parsedLng != null && parsedLng in -180.0..180.0) { "Longitude must be a number between -180 and 180" }
    return parsedLat to parsedLng
}

/**
 * Google Maps copies a location as one "23.8103, 90.4125" string. When that is pasted
 * into either field, this splits it into its two numbers; anything else returns null.
 */
fun splitPastedCoordinates(text: String): Pair<String, String>? {
    val parts = text.split(',').map { it.trim() }
    if (parts.size != 2 || parts.any { it.toDoubleOrNull() == null }) return null
    return parts[0] to parts[1]
}
