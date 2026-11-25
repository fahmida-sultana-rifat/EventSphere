package com.eventsphere.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The Teacher/Admin portal's pages. They live inside the one TeacherDashboard destination
 * (the panel switches between them), so unlike the Student and Organizer tabs they carry
 * no route. Reports is reached from Home rather than taking a sixth tab.
 */
enum class TeacherTab(val label: String) {
    HOME("Home"),
    CLUBS("Clubs"),
    ORGANIZERS("Organizers"),
    APPROVALS("Approvals"),
    COMMENTS("Comments")
}

private fun TeacherTab.icon(selected: Boolean): ImageVector = when (this) {
    TeacherTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    TeacherTab.CLUBS -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
    TeacherTab.ORGANIZERS -> if (selected) Icons.Filled.ManageAccounts else Icons.Outlined.ManageAccounts
    TeacherTab.APPROVALS -> if (selected) Icons.Filled.EventAvailable else Icons.Outlined.EventAvailable
    TeacherTab.COMMENTS -> if (selected) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline
}

/** The Teacher/Admin portal's tabs, on the same bar the Student portal uses. */
@Composable
fun TeacherBottomBar(
    currentTab: TeacherTab,
    onTabSelected: (TeacherTab) -> Unit,
    onTabRoot: Boolean = true
) {
    PortalBottomBar(
        tabs = TeacherTab.entries,
        currentTab = currentTab,
        label = { it.label },
        icon = { tab, selected -> tab.icon(selected) },
        onTabSelected = onTabSelected,
        onTabRoot = onTabRoot
    )
}
