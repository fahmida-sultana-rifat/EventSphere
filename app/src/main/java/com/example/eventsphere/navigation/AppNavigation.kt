package com.eventsphere.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.eventsphere.app.model.UserRole
import com.eventsphere.app.screens.HomeScreen
import com.eventsphere.app.screens.organizer.CreateEventScreen
import com.eventsphere.app.screens.organizer.EventManageScreen
import com.eventsphere.app.screens.organizer.OrganizerDashboardScreen
import com.eventsphere.app.screens.organizer.OrganizerLoginScreen
import com.eventsphere.app.screens.organizer.OrganizerProfileScreen
import com.eventsphere.app.screens.organizer.OrganizerRegisterScreen
import com.eventsphere.app.screens.student.StudentDashboardScreen
import com.eventsphere.app.screens.student.StudentEventDetailScreen
import com.eventsphere.app.screens.student.StudentExploreScreen
import com.eventsphere.app.screens.student.StudentLoginScreen
import com.eventsphere.app.screens.student.StudentProfileScreen
import com.eventsphere.app.screens.student.StudentRegistrationScreen
import com.eventsphere.app.screens.student.StudentSavedScreen
import com.eventsphere.app.screens.teacher.TeacherLoginScreen
import com.eventsphere.app.screens.teacher.TeacherPanelScreen
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.OrganizerTab
import com.eventsphere.app.ui.components.StudentTab
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.ThemeViewModel
import com.eventsphere.app.viewmodel.OrganizerViewModel
import com.eventsphere.app.viewmodel.SessionViewModel

/** Each role's one portal entry point. */
private fun portalRoute(role: UserRole): String = when (role) {
    UserRole.STUDENT -> Screen.StudentDashboard.route
    UserRole.ORGANIZER -> Screen.OrganizerDashboard.route
    UserRole.TEACHER_ADMIN -> Screen.TeacherDashboard.route
}

/**
 * Single source of truth for app navigation. The app has exactly three roles
 * ([UserRole]), each with exactly one portal:
 *
 *   Student       : Home -> StudentLogin / StudentRegister
 *                   -> [StudentDashboard, StudentExplore, StudentSaved, StudentProfile] -> StudentEventDetail
 *   Organizer     : Home -> OrganizerLogin / OrganizerRegister
 *                   -> [OrganizerDashboard, OrganizerProfile]
 *                   -> OrganizerCreateEvent / OrganizerEventManage -> OrganizerEditEvent
 *   Teacher/Admin : Home -> TeacherLogin -> TeacherDashboard (one panel; its drawer switches pages)
 *
 * Guards: each login only accepts its own role (FirebaseAuthManager.loginAs), and every
 * portal destination is wrapped in [RoleGuard], so no route shows to another role's
 * account. A successful login clears the back stack, so Back from a portal's first
 * screen leaves the app instead of returning to a login form. Every logout (and any
 * denied guard) goes through [endSession], which signs out and returns to Home.
 * A session that survives an app restart reopens on its own role's portal.
 */
@Composable
fun AppNavigation(themeViewModel: ThemeViewModel) {
    val navController = rememberNavController()
    val orgViewModel: OrganizerViewModel = viewModel()
    val session: SessionViewModel = viewModel()

    // Session persistence: FirebaseAuth keeps the account signed in across restarts, so
    // the app reopens on that account's own portal. Decided once (null = still resolving)
    // and saved, because the NavHost's start destination must never change under it.
    var startDestination by rememberSaveable {
        mutableStateOf(if (session.isSignedIn()) null else Screen.Home.route)
    }
    LaunchedEffect(Unit) {
        if (startDestination != null) return@LaunchedEffect
        // Null when the role can't be read (e.g. offline, no cached profile): open Home.
        // The session isn't ended over that; logging in again, or a RoleGuard, settles it.
        val role = session.resolveRole()
        if (role == UserRole.STUDENT) themeViewModel.syncThemeForCurrentUser()
        startDestination = role?.let(::portalRoute) ?: Screen.Home.route
    }

    val resolvedStart = startDestination
    if (resolvedStart == null) {
        LoadingState(Modifier.fillMaxSize().background(LocalAppColors.current.background))
        return
    }

    /** Records the verified role and opens that role's portal as the only back stack entry. */
    fun enterPortal(role: UserRole) {
        session.onSignedIn(role)
        navController.navigate(portalRoute(role)) {
            // Clear the whole pre-login stack so Back from the portal can never
            // land on the login form of an active session.
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    /** The one logout path for all three portals, also used when a RoleGuard denies access. */
    fun endSession() {
        orgViewModel.clearSession() // resets organizer state kept for the whole graph
        session.signOut()
        navController.navigate(Screen.Home.route) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
        // Switching student tabs saves each tab's state and ViewModel for restoreState,
        // and popping the whole stack above doesn't discard those. Without this the next
        // student to sign in on this device got the previous one's Explore search,
        // saved list and profile restored (briefly shown before reloading).
        StudentTab.entries.forEach { navController.clearBackStack(it.route) }
        // Organizer tabs save state the same way (now that Profile is a real tab).
        OrganizerTab.entries.forEach { navController.clearBackStack(it.route) }
    }

    /**
     * Runs [action] only while [entry] is the screen on top. A second tap that lands
     * during a navigation transition otherwise acts twice: Back tapped twice on Student
     * Login popped Home as well and left a blank screen, and a double-tapped event
     * stacked two detail screens.
     */
    fun ifOnTop(entry: NavBackStackEntry, action: () -> Unit) {
        if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) action()
    }

    // Shared handler so every student tab (Home/Explore/Saved/Profile) navigates the same way:
    // single top, restoring/saving state so switching tabs doesn't lose scroll position or re-fetch.
    fun onTabSelected(tab: StudentTab) {
        navController.navigate(tab.route) {
            popUpTo(Screen.StudentDashboard.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun onOrgTabSelected(tab: OrganizerTab) {
        navController.navigate(tab.route) {
            popUpTo(Screen.OrganizerDashboard.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(navController = navController, startDestination = resolvedStart) {

        composable(Screen.Home.route) { entry ->
            HomeScreen(
                onStudentLogin = { ifOnTop(entry) { navController.navigate(Screen.StudentLogin.route) } },
                onStudentRegister = { ifOnTop(entry) { navController.navigate(Screen.StudentRegister.route) } },
                onOrganizerLogin = { ifOnTop(entry) { navController.navigate(Screen.OrganizerLogin.route) } },
                onOrganizerRegister = { ifOnTop(entry) { navController.navigate(Screen.OrganizerRegister.route) } },
                onTeacherLogin = { ifOnTop(entry) { navController.navigate(Screen.TeacherLogin.route) } }
            )
        }

        composable(Screen.StudentLogin.route) { entry ->
            StudentLoginScreen(
                onBack = { ifOnTop(entry) { navController.popBackStack() } },
                onLoginSuccess = {
                    themeViewModel.syncThemeForCurrentUser()
                    enterPortal(UserRole.STUDENT)
                },
                onNavigateToRegister = { ifOnTop(entry) {
                    navController.navigate(Screen.StudentRegister.route) {
                        popUpTo(Screen.StudentLogin.route) { inclusive = true }
                    }
                } }
            )
        }

        composable(Screen.StudentRegister.route) { entry ->
            StudentRegistrationScreen(
                onBack = { ifOnTop(entry) { navController.popBackStack() } },
                onRegisterSuccess = {
                    themeViewModel.syncThemeForCurrentUser()
                    enterPortal(UserRole.STUDENT)
                },
                onNavigateToLogin = { ifOnTop(entry) {
                    navController.navigate(Screen.StudentLogin.route) {
                        popUpTo(Screen.StudentRegister.route) { inclusive = true }
                    }
                } }
            )
        }

        // ---- Student portal (guarded) ----
        composable(Screen.StudentDashboard.route) { entry ->
            RoleGuard(UserRole.STUDENT, session, onDenied = ::endSession) {
                StudentDashboardScreen(
                    onOpenEvent = { eventId ->
                        ifOnTop(entry) { navController.navigate(Screen.StudentEventDetail.createRoute(eventId)) }
                    },
                    onTabSelected = ::onTabSelected
                )
            }
        }

        composable(Screen.StudentExplore.route) { entry ->
            RoleGuard(UserRole.STUDENT, session, onDenied = ::endSession) {
                StudentExploreScreen(
                    onOpenEvent = { eventId ->
                        ifOnTop(entry) { navController.navigate(Screen.StudentEventDetail.createRoute(eventId)) }
                    },
                    onTabSelected = ::onTabSelected
                )
            }
        }

        composable(Screen.StudentSaved.route) { entry ->
            RoleGuard(UserRole.STUDENT, session, onDenied = ::endSession) {
                StudentSavedScreen(
                    onOpenEvent = { eventId ->
                        ifOnTop(entry) { navController.navigate(Screen.StudentEventDetail.createRoute(eventId)) }
                    },
                    onTabSelected = ::onTabSelected
                )
            }
        }

        composable(Screen.StudentProfile.route) {
            RoleGuard(UserRole.STUDENT, session, onDenied = ::endSession) {
                StudentProfileScreen(
                    currentThemeMode = themeViewModel.themeMode,
                    onThemeSelected = { mode -> themeViewModel.setTheme(mode) },
                    onTabSelected = ::onTabSelected,
                    onLoggedOut = ::endSession
                )
            }
        }

        composable(
            route = Screen.StudentEventDetail.route,
            arguments = listOf(navArgument("eventId") { type = NavType.StringType })
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getString("eventId") ?: ""
            RoleGuard(UserRole.STUDENT, session, onDenied = ::endSession) {
                StudentEventDetailScreen(
                    eventId = eventId,
                    onBack = { ifOnTop(backStackEntry) { navController.popBackStack() } }
                )
            }
        }

        // ---- Organizer auth ----
        composable(Screen.OrganizerLogin.route) { entry ->
            OrganizerLoginScreen(
                onBack = { ifOnTop(entry) { navController.popBackStack() } },
                onLoginSuccess = { enterPortal(UserRole.ORGANIZER) },
                onNavigateToRegister = { ifOnTop(entry) {
                    navController.navigate(Screen.OrganizerRegister.route) {
                        popUpTo(Screen.OrganizerLogin.route) { inclusive = true }
                    }
                } }
            )
        }
        composable(Screen.OrganizerRegister.route) { entry ->
            OrganizerRegisterScreen(
                onBack = { ifOnTop(entry) { navController.popBackStack() } },
                onRegisterSuccess = { enterPortal(UserRole.ORGANIZER) },
                onNavigateToLogin = { ifOnTop(entry) {
                    navController.navigate(Screen.OrganizerLogin.route) {
                        popUpTo(Screen.OrganizerRegister.route) { inclusive = true }
                    }
                } }
            )
        }

        // ---- Organizer portal (guarded) ----
        composable(Screen.OrganizerDashboard.route) { entry ->
            RoleGuard(UserRole.ORGANIZER, session, onDenied = ::endSession) {
                OrganizerDashboardScreen(
                    vm = orgViewModel,
                    onCreateEvent = {
                        ifOnTop(entry) { navController.navigate(Screen.OrganizerCreateEvent.route) }
                    },
                    onOpenEvent = { eventId, tab ->
                        ifOnTop(entry) {
                            navController.navigate(Screen.OrganizerEventManage.createRoute(eventId, tab?.key))
                        }
                    },
                    onTabSelected = ::onOrgTabSelected,
                    onLogout = ::endSession
                )
            }
        }
        composable(Screen.OrganizerProfile.route) {
            RoleGuard(UserRole.ORGANIZER, session, onDenied = ::endSession) {
                OrganizerProfileScreen(
                    vm = orgViewModel,
                    onTabSelected = ::onOrgTabSelected,
                    onLogout = ::endSession
                )
            }
        }
        composable(Screen.OrganizerCreateEvent.route) { entry ->
            RoleGuard(UserRole.ORGANIZER, session, onDenied = ::endSession) {
                CreateEventScreen(
                    vm = orgViewModel,
                    eventId = null,
                    onDone = { ifOnTop(entry) { navController.popBackStack() } },
                    onCancel = { ifOnTop(entry) { navController.popBackStack() } }
                )
            }
        }
        composable(
            route = Screen.OrganizerEditEvent.route,
            arguments = listOf(navArgument("eventId") { type = NavType.StringType })
        ) { entry ->
            val eventId = entry.arguments?.getString("eventId") ?: ""
            RoleGuard(UserRole.ORGANIZER, session, onDenied = ::endSession) {
                CreateEventScreen(
                    vm = orgViewModel,
                    eventId = eventId,
                    onDone = { ifOnTop(entry) { navController.popBackStack() } },
                    onCancel = { ifOnTop(entry) { navController.popBackStack() } }
                )
            }
        }
        composable(
            route = Screen.OrganizerEventManage.route,
            arguments = listOf(
                navArgument("eventId") { type = NavType.StringType },
                navArgument("tab") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getString("eventId") ?: ""
            val tab = backStackEntry.arguments?.getString("tab")
            RoleGuard(UserRole.ORGANIZER, session, onDenied = ::endSession) {
                EventManageScreen(
                    eventId = eventId,
                    initialTab = tab,
                    onBack = { ifOnTop(backStackEntry) { navController.popBackStack() } },
                    onEditEvent = { id ->
                        ifOnTop(backStackEntry) { navController.navigate(Screen.OrganizerEditEvent.createRoute(id)) }
                    },
                    onTabSelected = { tab ->
                        ifOnTop(backStackEntry) {
                            // Dashboard is right below this screen: go back to it rather
                            // than through the tab switch, which would save this screen's
                            // state for a restore that never comes.
                            val backToDashboard = tab == OrganizerTab.DASHBOARD &&
                                navController.popBackStack(Screen.OrganizerDashboard.route, inclusive = false)
                            if (!backToDashboard) onOrgTabSelected(tab)
                        }
                    }
                )
            }
        }

        // ---- Teacher/Admin auth (one login; accounts are issued, no sign-up) ----
        composable(Screen.TeacherLogin.route) { entry ->
            TeacherLoginScreen(
                onBack = { ifOnTop(entry) { navController.popBackStack() } },
                onLoginSuccess = { enterPortal(UserRole.TEACHER_ADMIN) }
            )
        }

        // ---- Teacher/Admin portal (guarded) ----
        composable(Screen.TeacherDashboard.route) {
            RoleGuard(UserRole.TEACHER_ADMIN, session, onDenied = ::endSession) {
                TeacherPanelScreen(onLogout = ::endSession)
            }
        }
    }
}
