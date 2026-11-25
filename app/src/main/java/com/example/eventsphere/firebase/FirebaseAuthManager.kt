package com.eventsphere.app.firebase

import com.eventsphere.app.model.UserRole
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** Thrown when an account signs in through a portal that isn't its role's portal. */
class WrongRoleException(expected: UserRole) :
    SecurityException("This account does not have ${expected.displayName} access.")

/**
 * Wraps FirebaseAuth so ViewModels never talk to the Firebase SDK directly, and is the
 * single place that decides which [UserRole] an account has. Every portal's login goes
 * through [loginAs], so an account can only ever enter its own role's portal.
 *
 * It is also the only place that creates accounts ([registerWithEmail]) and signs out
 * ([signOut]); repositories only read and write Firestore/Storage data.
 */
class FirebaseAuthManager {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Creates a Student or Organizer account with email/password and signs it in.
     * Teacher/Admin accounts are issued by the university, never created in the app.
     * Throws the underlying FirebaseAuthException on failure (e.g. email already in use).
     */
    suspend fun registerWithEmail(email: String, password: String): FirebaseUser {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        return result.user ?: throw IllegalStateException("Registration succeeded but no user was returned.")
    }

    /**
     * Undoes [registerWithEmail] when the role's profile couldn't be written. Without
     * this the email stays taken by an account that has no role, so it can neither sign
     * in to any portal nor register again. Best-effort: always ends signed out.
     */
    suspend fun discardNewAccount(user: FirebaseUser) {
        runCatching { user.delete().await() }
        auth.signOut()
    }

    /**
     * Signs in and confirms the account has [role]. Any other account is signed straight
     * back out and [WrongRoleException] is thrown, so e.g. an organizer can't use the
     * Student login, and a student can't use the Teacher/Admin login.
     */
    suspend fun loginAs(email: String, password: String, role: UserRole): FirebaseUser {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        val user = result.user ?: throw IllegalStateException("Login succeeded but no user was returned.")

        val allowed = try {
            hasRole(user.uid, role)
        } catch (e: Exception) {
            auth.signOut()
            throw e
        }
        if (!allowed) {
            auth.signOut()
            throw WrongRoleException(role)
        }
        return user
    }

    /**
     * Checks one role with only the read that role needs: a student profile lives in
     * students/{uid}, organizer and Teacher/Admin roles in users/{uid}.role.
     */
    suspend fun hasRole(uid: String, role: UserRole): Boolean = when (role) {
        UserRole.STUDENT ->
            db.collection("students").document(uid).get().await().exists()
        UserRole.ORGANIZER, UserRole.TEACHER_ADMIN ->
            UserRole.fromFirestore(
                db.collection("users").document(uid).get().await().text("role")
            ) == role
    }

    /**
     * The signed-in account's role, or null when signed out or the role can't be read.
     * Decided exactly as [hasRole] decides it, so a restored session never lands in a
     * portal its own login would refuse.
     */
    suspend fun fetchCurrentRole(): UserRole? {
        val uid = auth.currentUser?.uid ?: return null
        // Only staff roles come from users/{uid}. A users document saying "student" (as
        // the original Teacher/Admin project wrote them) used to open the Student portal
        // here, although Student login requires students/{uid} and rejects that account.
        val staffRole = runCatching {
            UserRole.fromFirestore(db.collection("users").document(uid).get().await().text("role"))
        }.getOrNull()?.takeIf { it != UserRole.STUDENT }
        if (staffRole != null) return staffRole
        val isStudent = runCatching { hasRole(uid, UserRole.STUDENT) }.getOrDefault(false)
        return if (isStudent) UserRole.STUDENT else null
    }

    fun sendPasswordReset(email: String, onComplete: (Boolean, String?) -> Unit) {
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener { onComplete(true, null) }
            .addOnFailureListener { e -> onComplete(false, e.message) }
    }

    fun signOut() {
        auth.signOut()
    }

    fun isLoggedIn(): Boolean = auth.currentUser != null
}
