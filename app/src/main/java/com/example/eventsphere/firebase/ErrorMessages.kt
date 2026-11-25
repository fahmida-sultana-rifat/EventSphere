package com.eventsphere.app.firebase

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.storage.StorageException

/**
 * What to tell the user about a failure. Screens used to show the raw exception text
 * ("PERMISSION_DENIED: Missing or insufficient permissions.", "Failed to get document
 * because the client is offline."), which reads like a crash and says nothing useful.
 *
 * Messages the app wrote for users (WrongRoleException, and the IllegalStateExceptions
 * repositories throw, e.g. "This event no longer exists or isn't yours to edit.") pass
 * through unchanged. Anything else becomes [fallback], and the original is logged, so
 * the cause is never lost.
 */
fun Throwable.userMessage(fallback: String): String {
    val known = when (this) {
        is WrongRoleException -> message
        is FirebaseNetworkException -> NO_CONNECTION
        is FirebaseFirestoreException -> when (code) {
            Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED -> NO_CONNECTION
            Code.PERMISSION_DENIED, Code.UNAUTHENTICATED -> NO_PERMISSION
            Code.NOT_FOUND -> "This no longer exists. It may have been deleted."
            else -> null
        }
        is StorageException -> when (errorCode) {
            StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> NO_CONNECTION
            StorageException.ERROR_NOT_AUTHORIZED, StorageException.ERROR_NOT_AUTHENTICATED -> NO_PERMISSION
            StorageException.ERROR_QUOTA_EXCEEDED -> "Storage is full right now. Please try again later."
            else -> null
        }
        is IllegalStateException -> message
        else -> null
    }
    if (known == null) Log.w("EventSphere", fallback, this)
    return known ?: fallback
}

private const val NO_CONNECTION = "No connection. Check your network and try again."
private const val NO_PERMISSION = "You don't have permission to do that. Try logging in again."
