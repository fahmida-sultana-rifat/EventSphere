package com.eventsphere.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.eventsphere.app.navigation.Screen

/**
 * Every tab has a real destination. (Events and Insights used to be placeholders
 * pointing back at the dashboard, which already lists events and shows the stats.)
 */
enum class OrganizerTab(val route: String, val label: String) {
    DASHBOARD(Screen.OrganizerDashboard.route, "Dashboard"),
    PROFILE(Screen.OrganizerProfile.route, "Profile")
}

private fun OrganizerTab.icon(selected: Boolean): ImageVector = when (this) {
    OrganizerTab.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    OrganizerTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}

/** The Organizer portal's tabs, on the same bar the Student portal uses. */
@Composable
fun OrganizerBottomBar(
    currentTab: OrganizerTab,
    onTabSelected: (OrganizerTab) -> Unit,
    onTabRoot: Boolean = true
) {
    PortalBottomBar(
        tabs = OrganizerTab.entries,
        currentTab = currentTab,
        label = { it.label },
        icon = { tab, selected -> tab.icon(selected) },
        onTabSelected = onTabSelected,
        onTabRoot = onTabRoot
    )
}
