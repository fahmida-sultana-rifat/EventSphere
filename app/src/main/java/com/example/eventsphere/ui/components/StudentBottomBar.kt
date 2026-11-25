package com.eventsphere.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.eventsphere.app.navigation.Screen

enum class StudentTab(val route: String, val label: String) {
    HOME(Screen.StudentDashboard.route, "Home"),
    EXPLORE(Screen.StudentExplore.route, "Explore"),
    SAVED(Screen.StudentSaved.route, "Saved"),
    PROFILE(Screen.StudentProfile.route, "Profile")
}

/** Filled when selected, outlined when not — the tabs previously mixed the two
 *  styles at random, so the icons alone didn't say which tab you were on. */
private fun StudentTab.icon(selected: Boolean): ImageVector = when (this) {
    StudentTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    StudentTab.EXPLORE -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
    StudentTab.SAVED -> if (selected) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
    StudentTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}

/**
 * The single bottom nav bar shared by Dashboard, Explore, Saved, and Profile so
 * every tab actually navigates (the earlier per-screen copies were static).
 * Rendered by [PortalBottomBar], the same bar every portal uses.
 */
@Composable
fun StudentBottomBar(currentTab: StudentTab, onTabSelected: (StudentTab) -> Unit) {
    PortalBottomBar(
        tabs = StudentTab.entries,
        currentTab = currentTab,
        label = { it.label },
        icon = { tab, selected -> tab.icon(selected) },
        onTabSelected = onTabSelected
    )
}
