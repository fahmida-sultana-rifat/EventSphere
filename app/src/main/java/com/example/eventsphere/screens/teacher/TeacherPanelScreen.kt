package com.eventsphere.app.screens.teacher

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.model.ClubModel
import com.eventsphere.app.model.OrganizerAccount
import com.eventsphere.app.ui.components.ApprovalBadge
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.ErrorState
import com.eventsphere.app.ui.components.GreetingHeader
import com.eventsphere.app.ui.components.InitialAvatar
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.LogoutDialog
import com.eventsphere.app.ui.components.MetaLine
import com.eventsphere.app.ui.components.PageTitle
import com.eventsphere.app.ui.components.PortalTopBar
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.components.SecondaryButton
import com.eventsphere.app.ui.components.StatTile
import com.eventsphere.app.ui.components.TagBadge
import com.eventsphere.app.ui.components.TeacherBottomBar
import com.eventsphere.app.ui.components.TeacherTab
import com.eventsphere.app.ui.theme.ErrorRed
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.OrganizerAccent
import com.eventsphere.app.ui.theme.TeacherAccent
import com.eventsphere.app.viewmodel.TeacherViewModel

/**
 * The Teacher/Admin portal: one destination whose bottom bar switches between Home,
 * Clubs, Organizers, Approvals and Comments, with Reports pushed from Home. Built from
 * the same shared components as the Student and Organizer portals. System Back
 * closes Reports first, then returns any other tab to Home.
 */
@Composable
fun TeacherPanelScreen(
    onLogout: () -> Unit = {},
    vm: TeacherViewModel = viewModel()
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current

    var currentTab by rememberSaveable { mutableStateOf(TeacherTab.HOME) }
    var showReports by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Results of saves and reviews, shown the way the other portals show them.
    LaunchedEffect(vm.message) {
        vm.message?.let {
            vm.clearMessage()
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(it)
        }
    }

    // Reached without a Teacher/Admin session (e.g. signed out elsewhere): leave. A
    // Toast rather than a snackbar, because this screen is about to go away.
    LaunchedEffect(vm.accessDenied) {
        if (vm.accessDenied) {
            Toast.makeText(
                context,
                "This account does not have Teacher/Admin access.",
                Toast.LENGTH_LONG
            ).show()
            onLogout()
        }
    }

    BackHandler(enabled = showReports) {
        showReports = false
    }

    BackHandler(enabled = !showReports && currentTab != TeacherTab.HOME) {
        currentTab = TeacherTab.HOME
    }

    if (showLogoutConfirm) {
        LogoutDialog(
            destination = "the Teacher/Admin panel",
            onConfirm = {
                showLogoutConfirm = false
                // AppNavigation's endSession, the one sign-out path for every portal.
                onLogout()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (showReports) {
                PortalTopBar(title = "Reports", onBack = { showReports = false })
            }
        },
        bottomBar = {
            TeacherBottomBar(
                currentTab = currentTab,
                onTabSelected = {
                    currentTab = it
                    showReports = false
                },
                // Reports sits above Home, so tapping Home there closes it.
                onTabRoot = !showReports
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showReports) {
                ReportsContent(vm = vm)
            } else {
                when (currentTab) {
                    TeacherTab.HOME -> TeacherDashboardContent(
                        vm = vm,
                        onTabClick = { currentTab = it },
                        onReportsClick = { showReports = true },
                        onLogoutClick = { showLogoutConfirm = true }
                    )
                    TeacherTab.CLUBS -> ManageClubsContent(vm = vm)
                    TeacherTab.ORGANIZERS -> ManageOrganizersContent(vm = vm)
                    TeacherTab.APPROVALS -> EventApprovalsContent(vm = vm)
                    TeacherTab.COMMENTS -> CommentRemovalContent(vm = vm)
                }
            }
        }
    }
}


/* ---------------- SHARED PAGE PIECES ---------------- */

/** A tab page: a list with the portal's 20dp side padding, headed by a [PageTitle]. */
@Composable
private fun TeacherPage(
    title: String,
    subtitle: String,
    content: LazyListScope.() -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // 16dp above and below the title, as on the Student Explore and Saved tabs.
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                PageTitle(title, subtitle)
            }
        }
        content()
    }
}

/** A section heading inside a page, as on the Student and Organizer dashboards. */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = LocalAppColors.current.textPrimary,
        style = MaterialTheme.typography.titleMedium
    )
}

/** Approve (indigo) and Reject (red outline), disabled while the review is saving. */
@Composable
private fun ReviewButtons(
    busy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SecondaryButton(
            text = "Approve",
            onClick = onApprove,
            enabled = !busy,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = onReject,
            enabled = !busy,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
            modifier = Modifier.weight(1f)
        ) {
            Text("Reject")
        }
    }
}

/** Small indigo spinner in place of a row's actions while it saves. */
@Composable
private fun RowBusyIndicator() {
    CircularProgressIndicator(
        modifier = Modifier
            .padding(12.dp)
            .size(20.dp),
        color = IndigoPrimary,
        strokeWidth = 2.dp
    )
}


/* ---------------- DASHBOARD ---------------- */

@Composable
private fun TeacherDashboardContent(
    vm: TeacherViewModel,
    onTabClick: (TeacherTab) -> Unit,
    onReportsClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val stats = vm.stats

    LaunchedEffect(Unit) {
        vm.loadStats()
    }

    // Shows "…" until the first load lands, instead of a row of misleading zeros.
    fun statValue(value: Int): String = if (vm.statsLoaded) value.toString() else "…"

    val name = vm.profile?.name?.substringBefore(" ")?.ifBlank { null } ?: "Teacher"
    val statsError = vm.statsError

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        GreetingHeader(
            name = name,
            subtitle = "Teacher / Admin",
            avatarColor = TeacherAccent,
            subtitleIcon = Icons.Outlined.AdminPanelSettings
        ) {
            IconButton(onClick = onLogoutClick) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Log out", tint = colors.textMuted)
            }
        }

        Spacer(Modifier.height(16.dp))

        if (statsError != null && !vm.statsLoaded && !vm.statsLoading) {
            // The counts used to stay at "…" forever when they failed to load.
            ErrorState(
                title = "Couldn't load the overview",
                message = statsError,
                onRetry = { vm.loadStats() }
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClickableStatTile(
                    value = statValue(stats.pendingEvents),
                    label = "Pending approval",
                    icon = Icons.Outlined.HourglassEmpty,
                    modifier = Modifier.weight(1f),
                    onClick = { onTabClick(TeacherTab.APPROVALS) }
                )
                ClickableStatTile(
                    value = statValue(stats.totalEvents),
                    label = "Total events",
                    icon = Icons.Outlined.Event,
                    modifier = Modifier.weight(1f),
                    onClick = onReportsClick
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClickableStatTile(
                    value = statValue(stats.clubs),
                    label = "Clubs",
                    icon = Icons.Outlined.Groups,
                    modifier = Modifier.weight(1f),
                    onClick = { onTabClick(TeacherTab.CLUBS) }
                )
                ClickableStatTile(
                    value = statValue(stats.organizers),
                    label = "Organizers",
                    icon = Icons.Outlined.ManageAccounts,
                    modifier = Modifier.weight(1f),
                    onClick = { onTabClick(TeacherTab.ORGANIZERS) }
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle("Manage")
        Spacer(Modifier.height(10.dp))

        ManagementRow(
            title = "Event approvals",
            description = "Review and approve or reject submitted events",
            icon = Icons.Outlined.EventAvailable,
            onClick = { onTabClick(TeacherTab.APPROVALS) }
        )
        Spacer(Modifier.height(10.dp))
        ManagementRow(
            title = "Clubs",
            description = "Create, edit and manage university clubs",
            icon = Icons.Outlined.Groups,
            onClick = { onTabClick(TeacherTab.CLUBS) }
        )
        Spacer(Modifier.height(10.dp))
        ManagementRow(
            title = "Organizers",
            description = "Assign organizers to their clubs",
            icon = Icons.Outlined.ManageAccounts,
            onClick = { onTabClick(TeacherTab.ORGANIZERS) }
        )
        Spacer(Modifier.height(10.dp))
        ManagementRow(
            title = "Comment removal requests",
            description = "Review requests to remove inappropriate comments",
            icon = Icons.Outlined.ChatBubbleOutline,
            onClick = { onTabClick(TeacherTab.COMMENTS) }
        )
        Spacer(Modifier.height(10.dp))
        ManagementRow(
            title = "Reports",
            description = "Users, clubs and events across EventSphere",
            icon = Icons.Outlined.BarChart,
            onClick = onReportsClick
        )

        Spacer(Modifier.height(24.dp))
    }
}

/** A [StatTile] that opens the page behind its number. */
@Composable
private fun ClickableStatTile(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    StatTile(
        value = value,
        label = label,
        icon = icon,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    )
}

/** A [ListRowCard] linking to one area of the panel: icon, title, hint and a chevron. */
@Composable
private fun ManagementRow(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    ListRowCard(onClick = onClick) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(IndigoPrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text(description, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted
        )
    }
}


/* ---------------- CLUBS ---------------- */

@Composable
private fun ManageClubsContent(
    vm: TeacherViewModel
) {
    val colors = LocalAppColors.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingClub by remember { mutableStateOf<ClubModel?>(null) }
    // Deleting used to happen on a single tap of "Delete", with no way back.
    var deletingClub by remember { mutableStateOf<ClubModel?>(null) }

    TeacherPage(
        title = "Clubs",
        subtitle = "Create, edit and remove university clubs"
    ) {
        item {
            PrimaryButton(text = "Add new club", onClick = { showAddDialog = true })
        }

        item {
            Spacer(Modifier.height(4.dp))
            SectionTitle("Existing clubs")
        }

        val clubsError = vm.clubsError

        if (vm.clubsLoading) {
            item { LoadingState() }
        } else if (clubsError != null && vm.clubs.isEmpty()) {
            // A failed load used to show as "No clubs found."
            item {
                ErrorState(
                    title = "Couldn't load clubs",
                    message = clubsError,
                    onRetry = { vm.retryClubs() }
                )
            }
        } else if (vm.clubs.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Groups,
                    title = "No clubs yet",
                    message = "Tap \"Add new club\" to create the first one"
                )
            }
        } else {
            items(items = vm.clubs, key = { it.clubId }) { club ->
                val clubName = club.name.ifBlank { "Unnamed Club" }
                val busy = club.clubId in vm.busyIds

                ListRowCard {
                    InitialAvatar(name = clubName)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            clubName,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (club.description.isNotBlank()) {
                            Text(
                                club.description,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (club.organizerName.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            MetaLine(Icons.Outlined.Person, club.organizerName)
                        }
                    }
                    if (busy) {
                        RowBusyIndicator()
                    } else {
                        IconButton(onClick = { editingClub = club }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit $clubName", tint = colors.textMuted)
                        }
                        IconButton(onClick = { deletingClub = club }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete $clubName", tint = ErrorRed)
                        }
                    }
                }
            }
        }
    }

    deletingClub?.let { club ->
        AlertDialog(
            onDismissRequest = { deletingClub = null },
            title = { Text("Delete club?") },
            text = {
                Text(
                    "\"${club.name.ifBlank { "Unnamed Club" }}\" will be removed. " +
                        "Organizers assigned to it keep their accounts."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deletingClub = null
                    vm.deleteClub(club.clubId)
                }) {
                    Text("Delete", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingClub = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddDialog) {
        ClubDialog(
            title = "Add new club",
            initialName = "",
            initialDescription = "",
            saving = vm.isSavingClub,
            onDismiss = { showAddDialog = false },
            onSave = { name, description ->
                vm.addClub(name, description) {
                    showAddDialog = false
                }
            }
        )
    }

    editingClub?.let { club ->
        ClubDialog(
            title = "Edit club",
            initialName = club.name,
            initialDescription = club.description,
            saving = vm.isSavingClub,
            onDismiss = { editingClub = null },
            onSave = { name, description ->
                vm.updateClub(club.clubId, name, description) {
                    editingClub = null
                }
            }
        )
    }
}

@Composable
private fun ClubDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var description by remember(initialDescription) { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LabeledTextField(
                    label = "Club name",
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "e.g. Robotics Club",
                    colors = LocalAppColors.current
                )
                LabeledTextField(
                    label = "Description",
                    value = description,
                    onValueChange = { description = it },
                    placeholder = "What the club is about",
                    colors = LocalAppColors.current,
                    singleLine = false,
                    minLines = 3,
                    imeAction = ImeAction.Default,
                    capitalization = KeyboardCapitalization.Sentences
                )
            }
        },
        confirmButton = {
            // A blank name used to make Save silently do nothing, and a double tap
            // could add the same club twice.
            TextButton(
                onClick = { onSave(name.trim(), description.trim()) },
                enabled = name.isNotBlank() && !saving
            ) {
                Text(if (saving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}


/* ---------------- ORGANIZERS ---------------- */

@Composable
private fun ManageOrganizersContent(
    vm: TeacherViewModel
) {
    val colors = LocalAppColors.current

    var selectedOrganizer by remember { mutableStateOf<OrganizerAccount?>(null) }

    LaunchedEffect(Unit) {
        vm.loadOrganizers()
    }

    TeacherPage(
        title = "Organizers",
        subtitle = "Assign organizers to university clubs"
    ) {
        val organizersError = vm.organizersError

        if (vm.organizersLoading && vm.organizers.isEmpty()) {
            item { LoadingState() }
        } else if (organizersError != null && vm.organizers.isEmpty()) {
            // A failed load used to show as "No organizer accounts found."
            item {
                ErrorState(
                    title = "Couldn't load organizers",
                    message = organizersError,
                    onRetry = { vm.loadOrganizers() }
                )
            }
        } else if (vm.organizers.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.ManageAccounts,
                    title = "No organizers yet",
                    message = "Organizer accounts appear here once they register"
                )
            }
        } else {
            items(items = vm.organizers, key = { it.uid }) { organizer ->
                val displayName = organizer.displayName()
                val assigning = organizer.uid in vm.busyIds

                ListRowCard {
                    InitialAvatar(name = displayName, color = OrganizerAccent)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            displayName,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (organizer.email.isNotBlank() && organizer.email != displayName) {
                            MetaLine(Icons.Outlined.Email, organizer.email)
                        }
                        MetaLine(
                            Icons.Outlined.Groups,
                            organizer.clubName.ifBlank {
                                organizer.requestedClubName.ifBlank { null }
                                    ?.let { "Not assigned (requested $it)" }
                                    ?: "No club assigned"
                            }
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    if (assigning) {
                        RowBusyIndicator()
                    } else {
                        TextButton(onClick = { selectedOrganizer = organizer }) {
                            Text(
                                if (organizer.clubId.isBlank()) "Assign" else "Change",
                                color = IndigoPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    selectedOrganizer?.let { organizer ->
        AssignOrganizerDialog(
            organizer = organizer,
            clubs = vm.clubs,
            onDismiss = { selectedOrganizer = null },
            onAssign = { club ->
                vm.assignOrganizer(organizer, club) {
                    selectedOrganizer = null
                }
            }
        )
    }
}

private fun OrganizerAccount.displayName(): String =
    name.ifBlank { email }.ifBlank { "Organizer" }


/* ---------------- ASSIGN ORGANIZER DIALOG ---------------- */

@Composable
private fun AssignOrganizerDialog(
    organizer: OrganizerAccount,
    clubs: List<ClubModel>,
    onDismiss: () -> Unit,
    onAssign: (ClubModel) -> Unit
) {
    val colors = LocalAppColors.current

    // Starts on the organizer's current club, so the dialog shows where they are now.
    var selectedClub by remember {
        mutableStateOf(clubs.firstOrNull { it.clubId == organizer.clubId })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign club") },
        text = {
            Column {
                Text(
                    "Choose the club ${organizer.displayName()} organizes.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))

                if (clubs.isEmpty()) {
                    Text(
                        "No clubs yet. Add one on the Clubs tab first.",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    // Scrolls, so a long club list can't push the buttons off screen.
                    Column(
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        clubs.forEach { club ->
                            val selected = selectedClub?.clubId == club.clubId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) IndigoPrimary.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable { selectedClub = club }
                                    .padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { selectedClub = club },
                                    colors = RadioButtonDefaults.colors(selectedColor = IndigoPrimary)
                                )
                                Text(
                                    club.name.ifBlank { "Unnamed Club" },
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedClub?.let(onAssign) },
                // Re-assigning the club they already have would be a no-op write.
                enabled = selectedClub != null && selectedClub?.clubId != organizer.clubId
            ) {
                Text("Assign")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}


/* ---------------- EVENT APPROVALS ---------------- */

@Composable
private fun EventApprovalsContent(
    vm: TeacherViewModel
) {
    LaunchedEffect(Unit) {
        vm.loadPendingEvents()
    }

    TeacherPage(
        title = "Event approvals",
        subtitle = "Events organizers have submitted for review"
    ) {
        val pendingError = vm.pendingError

        if (vm.pendingLoading && vm.pendingEvents.isEmpty()) {
            item { LoadingState() }
        } else if (pendingError != null && vm.pendingEvents.isEmpty()) {
            // A failed load used to show as "No pending events."
            item {
                ErrorState(
                    title = "Couldn't load pending events",
                    message = pendingError,
                    onRetry = { vm.loadPendingEvents() }
                )
            }
        } else if (vm.pendingEvents.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.EventAvailable,
                    title = "All caught up",
                    message = "No events are waiting for approval"
                )
            }
        } else {
            items(items = vm.pendingEvents, key = { it.eventId }) { event ->
                // Organizer events carry the club name and a free-text `time`;
                // `dateLabel` is the Student module's display date.
                EventApprovalCard(
                    eventName = event.title.ifBlank { "Untitled Event" },
                    organizer = event.clubName.ifBlank { "Unknown Organizer" },
                    date = event.dateLabel.ifBlank { event.time }.ifBlank { "Date not available" },
                    // The reviewer used to approve without seeing where the event is,
                    // what kind it is, or what it's about.
                    venue = event.venue,
                    category = event.category,
                    description = event.description,
                    busy = event.eventId in vm.busyIds,
                    onApprove = { vm.approveEvent(event.eventId) },
                    onReject = { vm.rejectEvent(event.eventId) }
                )
            }
        }
    }
}

@Composable
private fun EventApprovalCard(
    eventName: String,
    organizer: String,
    date: String,
    venue: String,
    category: String,
    description: String,
    busy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val colors = LocalAppColors.current

    ListRowCard {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ApprovalBadge(status = "pending")
                if (category.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    TagBadge(text = category.uppercase())
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(eventName, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            MetaLine(Icons.Outlined.Groups, organizer)
            MetaLine(Icons.Outlined.CalendarToday, date)
            if (venue.isNotBlank()) {
                MetaLine(Icons.Outlined.LocationOn, venue)
            }
            if (description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = description,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            ReviewButtons(busy = busy, onApprove = onApprove, onReject = onReject)
        }
    }
}


/* ---------------- COMMENT REMOVAL ---------------- */

@Composable
private fun CommentRemovalContent(
    vm: TeacherViewModel
) {
    LaunchedEffect(Unit) {
        vm.loadRemovalRequests()
    }

    TeacherPage(
        title = "Comment removal",
        subtitle = "Requests from organizers to remove comments"
    ) {
        val requestsError = vm.requestsError

        if (vm.requestsLoading && vm.removalRequests.isEmpty()) {
            item { LoadingState() }
        } else if (requestsError != null && vm.removalRequests.isEmpty()) {
            // A failed load used to show as "No pending removal requests."
            item {
                ErrorState(
                    title = "Couldn't load removal requests",
                    message = requestsError,
                    onRetry = { vm.loadRemovalRequests() }
                )
            }
        } else if (vm.removalRequests.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "No removal requests",
                    message = "Requests from organizers to remove comments appear here"
                )
            }
        } else {
            items(items = vm.removalRequests, key = { it.requestId }) { request ->
                CommentRequestCard(
                    comment = request.commentText.ifBlank { "Comment not available" },
                    requestedBy = request.requestedBy.ifBlank { "Unknown" },
                    reason = request.reason.ifBlank { "No reason provided" },
                    busy = request.requestId in vm.busyIds,
                    onApprove = { vm.approveCommentRemoval(request) },
                    onReject = { vm.rejectCommentRemoval(request) }
                )
            }
        }
    }
}

@Composable
private fun CommentRequestCard(
    comment: String,
    requestedBy: String,
    reason: String,
    busy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val colors = LocalAppColors.current

    ListRowCard {
        Column(modifier = Modifier.weight(1f)) {
            TagBadge(text = "REMOVAL REQUEST", color = TeacherAccent)
            Spacer(Modifier.height(8.dp))
            Text(
                "“$comment”",
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(Modifier.height(6.dp))
            MetaLine(Icons.Outlined.Person, "Requested by $requestedBy")
            MetaLine(Icons.Outlined.Info, "Reason: $reason")
            Spacer(Modifier.height(12.dp))
            ReviewButtons(busy = busy, onApprove = onApprove, onReject = onReject)
        }
    }
}


/* ---------------- REPORTS ---------------- */

@Composable
private fun ReportsContent(
    vm: TeacherViewModel
) {
    val stats = vm.stats

    LaunchedEffect(Unit) {
        vm.loadStats()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // The report used to show every count as 0 until the numbers arrived.
        if (!vm.statsLoaded) {
            val statsError = vm.statsError
            item {
                if (statsError != null && !vm.statsLoading) {
                    ErrorState(
                        title = "Couldn't load reports",
                        message = statsError,
                        onRetry = { vm.loadStats() }
                    )
                } else {
                    LoadingState()
                }
            }
            return@LazyColumn
        }

        item { SectionTitle("People") }
        item {
            ReportTileRow(
                first = ReportTile(stats.totalUsers, "Users", Icons.Outlined.People),
                second = ReportTile(stats.students, "Students", Icons.Outlined.School)
            )
        }
        item {
            ReportTileRow(
                first = ReportTile(stats.organizers, "Organizers", Icons.Outlined.ManageAccounts),
                second = ReportTile(stats.teachers, "Teachers / Admins", Icons.Outlined.AdminPanelSettings)
            )
        }

        item {
            Spacer(Modifier.height(8.dp))
            SectionTitle("Events")
        }
        item {
            ReportTileRow(
                first = ReportTile(stats.totalEvents, "Total events", Icons.Outlined.Event),
                second = ReportTile(stats.approvedEvents, "Approved", Icons.Outlined.CheckCircleOutline)
            )
        }
        item {
            ReportTileRow(
                first = ReportTile(stats.pendingEvents, "Pending", Icons.Outlined.HourglassEmpty),
                second = ReportTile(stats.rejectedEvents, "Rejected", Icons.Outlined.Block)
            )
        }

        item {
            Spacer(Modifier.height(8.dp))
            SectionTitle("Clubs")
        }
        item {
            ReportTileRow(
                first = ReportTile(stats.clubs, "Clubs", Icons.Outlined.Groups),
                second = null
            )
        }
    }
}

private data class ReportTile(val value: Int, val label: String, val icon: ImageVector)

/** Two [StatTile]s side by side; an empty half keeps a lone tile at half width. */
@Composable
private fun ReportTileRow(first: ReportTile, second: ReportTile?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatTile(
            value = first.value.toString(),
            label = first.label,
            icon = first.icon,
            modifier = Modifier.weight(1f)
        )
        if (second != null) {
            StatTile(
                value = second.value.toString(),
                label = second.label,
                icon = second.icon,
                modifier = Modifier.weight(1f)
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}
