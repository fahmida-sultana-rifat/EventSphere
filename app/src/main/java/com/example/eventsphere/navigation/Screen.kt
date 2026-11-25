package com.eventsphere.app.navigation

/**
 * Centralized route names for every module (Student, Organizer, Teacher/Admin).
 */
sealed class Screen(val route: String) {
    object Home : Screen("home")

    // ---- Student module routes ----
    object StudentLogin : Screen("student_login")
    object StudentRegister : Screen("student_register")
    object StudentDashboard : Screen("student_dashboard")
    object StudentExplore : Screen("student_explore")
    object StudentSaved : Screen("student_saved")
    object StudentProfile : Screen("student_profile")
    object StudentEventDetail : Screen("student_event_detail/{eventId}") {
        fun createRoute(eventId: String) = "student_event_detail/$eventId"
    }

    // ---- Organizer module routes ----
    object OrganizerLogin : Screen("org_login")
    object OrganizerRegister : Screen("org_register")
    object OrganizerDashboard : Screen("org_dashboard")
    object OrganizerProfile : Screen("org_profile")
    object OrganizerCreateEvent : Screen("org_create_event")
    object OrganizerEditEvent : Screen("org_edit_event/{eventId}") {
        fun createRoute(eventId: String) = "org_edit_event/$eventId"
    }
    /** [tab] optionally opens a specific tab (see EventManageTab), e.g. from a quick action. */
    object OrganizerEventManage : Screen("org_event_manage/{eventId}?tab={tab}") {
        fun createRoute(eventId: String, tab: String? = null) =
            if (tab == null) "org_event_manage/$eventId" else "org_event_manage/$eventId?tab=$tab"
    }

    // ---- Teacher/Admin module routes (one role, one login, one portal) ----
    object TeacherLogin : Screen("teacher_login")
    object TeacherDashboard : Screen("teacher_dashboard")
}
