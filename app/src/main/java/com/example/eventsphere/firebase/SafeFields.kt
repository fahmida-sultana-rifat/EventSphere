package com.eventsphere.app.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

/*
 * Tolerant field readers. DocumentSnapshot.getString/getLong/getTimestamp throw when a
 * field holds another type (a teacher code saved as a number in the console, a date
 * saved as millis), which failed whole screens, and crashed the app outright inside the
 * clubs snapshot listener. These return null for a missing field or one that can't be
 * read as the wanted type, and callers pick their own fallback.
 */

/** The field as text: strings as-is, numbers and booleans converted, anything else null. */
fun DocumentSnapshot.text(field: String): String? = when (val value = get(field)) {
    is String -> value
    is Number, is Boolean -> value.toString()
    else -> null
}

/** The field as a whole number, from any numeric type. */
fun DocumentSnapshot.longOrNull(field: String): Long? = (get(field) as? Number)?.toLong()

/** The field as a Firestore Timestamp, or null for any other type. */
fun DocumentSnapshot.timestampOrNull(field: String): Timestamp? = get(field) as? Timestamp
