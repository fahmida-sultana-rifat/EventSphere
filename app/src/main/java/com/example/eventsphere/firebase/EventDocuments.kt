package com.eventsphere.app.firebase

import com.eventsphere.app.model.EventModel
import com.google.firebase.firestore.DocumentSnapshot

/**
 * The one way every module turns an `events` document into an [EventModel]. Students,
 * Organizers and Teacher/Admin used to each have their own copy, and they disagreed:
 * only the Student copy filled `dateLabel` from `time`, only the Organizer and
 * Teacher/Admin copies applied the [EventApproval] rule, and none resolved the image
 * or capacity aliases.
 *
 *  - The document ID is the event's identity (the `eventId` field is only a mirror).
 *  - The approval status is read with [EventApproval], so all portals agree on it.
 *  - Each pair of alias fields is filled from whichever one the writer set:
 *    `dateLabel`/`time`, `imageUrl`/`bannerUrl`, `capacity`/`registrationLimit`.
 *
 * Returns null for a document that can't be deserialized, so one malformed event
 * never fails a whole list.
 */
fun DocumentSnapshot.toEventModel(): EventModel? {
    val event = runCatching { toObject(EventModel::class.java) }.getOrNull() ?: return null
    return event.copy(
        eventId = id,
        approvalStatus = EventApproval.of(this),
        dateLabel = event.dateLabel.ifBlank { event.time },
        time = event.time.ifBlank { event.dateLabel },
        imageUrl = event.imageUrl.ifBlank { event.bannerUrl },
        bannerUrl = event.bannerUrl.ifBlank { event.imageUrl },
        capacity = event.capacity.takeIf { it > 0 } ?: event.registrationLimit,
        registrationLimit = event.registrationLimit.takeIf { it > 0 } ?: event.capacity
    )
}
