package com.eventsphere.app.viewmodel

import androidx.lifecycle.ViewModel
import com.eventsphere.app.firebase.FirebaseAuthManager
import com.eventsphere.app.model.UserRole

/**
 * The signed-in account's [UserRole], shared by the whole nav graph so RoleGuard can
 * check every portal destination without a Firestore read on each navigation.
 *
 * Logins record the role they just verified with [onSignedIn]; after a process
 * restore (nothing recorded yet) [resolveRole] reads it once from Firestore.
 */
class SessionViewModel(
    private val authManager: FirebaseAuthManager = FirebaseAuthManager()
) : ViewModel() {

    private var roleUid: String? = null
    private var role: UserRole? = null

    /** True when FirebaseAuth has a persisted session (it survives app restarts). */
    fun isSignedIn(): Boolean = authManager.isLoggedIn()

    /** The recorded role, only if it belongs to the account that is signed in right now. */
    fun cachedRole(): UserRole? {
        val uid = authManager.currentUser?.uid ?: return null
        return role.takeIf { roleUid == uid }
    }

    fun onSignedIn(verifiedRole: UserRole) {
        roleUid = authManager.currentUser?.uid
        role = verifiedRole
    }

    suspend fun resolveRole(): UserRole? {
        cachedRole()?.let { return it }
        val resolved = authManager.fetchCurrentRole()
        if (resolved != null) onSignedIn(resolved) else clear()
        return resolved
    }

    /** The one sign-out for all three portals (called by AppNavigation's endSession). */
    fun signOut() {
        authManager.signOut()
        clear()
    }

    private fun clear() {
        roleUid = null
        role = null
    }
}
