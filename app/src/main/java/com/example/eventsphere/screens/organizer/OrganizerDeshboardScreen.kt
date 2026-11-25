package com.eventsphere.app.screens.organizer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.AssignmentInd
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.ErrorState
import com.eventsphere.app.ui.components.GreetingHeader
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.LogoutDialog
import com.eventsphere.app.ui.components.MetaLine
import com.eventsphere.app.ui.components.OrganizerBottomBar
import com.eventsphere.app.ui.components.OrganizerTab
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.components.RowThumbnail
import com.eventsphere.app.ui.components.StatTile
import com.eventsphere.app.ui.components.ApprovalBadge
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.OrganizerAccent
import com.eventsphere.app.viewmodel.OrganizerViewModel
import kotlinx.coroutines.launch

/** Organizer home, laid out like the Student dashboard. */
@Composable
fun OrganizerDashboardScreen(
    vm: OrganizerViewModel,
    onCreateEvent: () -> Unit,
    onOpenEvent: (eventId: String, tab: EventManageTab?) -> Unit,
    onTabSelected: (OrganizerTab) -> Unit,
    onLogout: () -> Unit
) {
    val colors = LocalAppColors.current

    LaunchedEffect(Unit) {
        vm.loadDashboard()
    }

    var showLogoutConfirm by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    /** Quick actions open the newest event on the matching tab. */
    fun quickAction(tab: EventManageTab) {
        val newest = vm.myEvents.firstOrNull()
        if (newest != null) {
            onOpenEvent(newest.eventId, tab)
        } else {
            // Used to do nothing at all without an event.
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Create an event first.")
            }
        }
    }

    if (showLogoutConfirm) {
        LogoutDialog(
            destination = "your Organizer dashboard",
            onConfirm = {
                showLogoutConfirm = false
                onLogout()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            OrganizerBottomBar(
                currentTab = OrganizerTab.DASHBOARD,
                onTabSelected = onTabSelected
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            GreetingHeader(
                name = vm.organizerName.substringBefore(" "),
                subtitle = vm.clubName,
                avatarColor = OrganizerAccent,
                subtitleIcon = Icons.Outlined.Groups
            ) {
                IconButton(onClick = { showLogoutConfirm = true }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Log out", tint = colors.textMuted)
                }
            }

            Spacer(Modifier.height(16.dp))
            // IntrinsicSize.Min + fillMaxHeight gives the three tiles the tallest one's
            // height; a label that wrapped ("Active events") left the others shorter.
            // "Registered" as on the event screens: "Registrations" broke mid-word.
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    value = vm.activeEventsCount.toString(),
                    label = "Active events",
                    icon = Icons.Outlined.Event,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                StatTile(
                    value = vm.totalRegistrations.toString(),
                    label = "Registered",
                    icon = Icons.Outlined.Groups,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                StatTile(
                    value = vm.attendanceRate,
                    label = "Attendance",
                    icon = Icons.Outlined.Insights,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            Spacer(Modifier.height(16.dp))
            PrimaryButton(text = "Create event", onClick = onCreateEvent)

            Spacer(Modifier.height(18.dp))
            Text("Manage events", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))

            val loadError = vm.loadError
            when {
                // "No events" used to show while the list was still loading.
                vm.isLoading && vm.myEvents.isEmpty() -> LoadingState()

                // Load failures were stored but never shown.
                loadError != null && vm.myEvents.isEmpty() -> {
                    ErrorState(
                        title = "Couldn't load your events",
                        message = loadError,
                        onRetry = { vm.loadDashboard() }
                    )
                }

                vm.myEvents.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Outlined.CalendarToday,
                        title = "No events yet",
                        message = "Tap \"Create event\" to send your first one for approval"
                    )
                }

                else -> {
                    vm.myEvents.forEach { event ->
                        OrgEventListItem(
                            event = event,
                            registeredCount = vm.eventStats[event.eventId]?.registered ?: 0,
                            onClick = { onOpenEvent(event.eventId, null) }
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Quick actions", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionItem(
                    label = "Mark attendance",
                    icon = Icons.Outlined.CheckCircleOutline,
                    modifier = Modifier.weight(1f),
                    onClick = { quickAction(EventManageTab.ATTENDANCE) }
                )
                QuickActionItem(
                    label = "Upload event media",
                    icon = Icons.Outlined.CloudUpload,
                    modifier = Modifier.weight(1f),
                    onClick = { quickAction(EventManageTab.MEDIA) }
                )
                QuickActionItem(
                    label = "Issue certificates",
                    icon = Icons.Outlined.AssignmentInd,
                    modifier = Modifier.weight(1f),
                    onClick = { quickAction(EventManageTab.CERTIFICATES) }
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

/** An event row in the Student row style, with its approval status on the right. */
@Composable
fun OrgEventListItem(event: EventModel, registeredCount: Int, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    ListRowCard(onClick = onClick) {
        RowThumbnail(54.dp, imageUrl = event.imageUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(event.title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            MetaLine(
                Icons.Outlined.Groups,
                listOf("$registeredCount registered", event.time)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
            )
        }
        Spacer(Modifier.width(8.dp))
        ApprovalBadge(status = event.approvalStatus)
    }
}

@Composable
private fun QuickActionItem(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            color = colors.textPrimary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

