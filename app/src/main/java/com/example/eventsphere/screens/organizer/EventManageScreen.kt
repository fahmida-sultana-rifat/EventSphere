package com.eventsphere.app.screens.organizer

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.ui.components.ApprovalBadge
import com.eventsphere.app.ui.components.ChipRow
import com.eventsphere.app.ui.components.ErrorState
import com.eventsphere.app.ui.components.InfoRow
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.OrganizerBottomBar
import com.eventsphere.app.ui.components.OrganizerTab
import com.eventsphere.app.ui.components.PortalTopBar
import com.eventsphere.app.ui.components.StatTile
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.OrgEventManageViewModel

/** The management tabs, keyed for the route's optional `tab` argument. */
enum class EventManageTab(val key: String, val label: String) {
    REGISTRATIONS("registrations", "Registrations"),
    ATTENDANCE("attendance", "Attendance"),
    CERTIFICATES("certificates", "Certificates"),
    REVIEWS("reviews", "Reviews"),
    MEDIA("media", "Media");

    companion object {
        fun fromKey(key: String?): EventManageTab = entries.firstOrNull { it.key == key } ?: REGISTRATIONS
    }
}

/**
 * One event's management screen: summary and live counts on top, then the
 * registration, attendance, certificate, review and media tabs, backed by
 * [OrgEventManageViewModel] (scoped to this screen, so each event loads fresh).
 * Laid out like the Student event detail screen.
 */
@Composable
fun EventManageScreen(
    eventId: String,
    initialTab: String?,
    onBack: () -> Unit,
    onEditEvent: (String) -> Unit,
    onTabSelected: (OrganizerTab) -> Unit,
    vm: OrgEventManageViewModel = viewModel()
) {
    val colors = LocalAppColors.current

    LaunchedEffect(eventId) { vm.loadEventData(eventId) }

    var selectedTab by rememberSaveable { mutableStateOf(EventManageTab.fromKey(initialTab)) }

    val snackbarHostState = remember { SnackbarHostState() }
    val errorMessage = vm.errorMessage
    LaunchedEffect(errorMessage) {
        // A load failure with no event gets the full retry state below instead.
        if (errorMessage != null && vm.event != null) {
            snackbarHostState.showSnackbar(errorMessage)
            vm.clearError()
        }
    }

    val event = vm.event

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            PortalTopBar(title = "Manage event", onBack = onBack) {
                if (event != null) {
                    IconButton(onClick = { onEditEvent(event.eventId) }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit event", tint = colors.textPrimary)
                    }
                }
            }
        },
        bottomBar = {
            OrganizerBottomBar(
                currentTab = OrganizerTab.DASHBOARD,
                onTabSelected = onTabSelected,
                // Dashboard is highlighted here but this isn't its screen; tapping it
                // used to do nothing instead of going back to the dashboard.
                onTabRoot = false
            )
        }
    ) { padding ->
        when {
            vm.isLoading && event == null -> LoadingState(Modifier.fillMaxSize().padding(padding))

            event == null -> {
                // Previously an event that couldn't be found left a spinner forever.
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (vm.loadFailed) {
                        ErrorState(
                            title = "Couldn't load this event",
                            message = vm.errorMessage ?: "Please check your connection.",
                            onRetry = { vm.clearError(); vm.retry() }
                        )
                    } else {
                        Text(
                            "This event couldn't be found.",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        ApprovalBadge(status = event.approvalStatus)
                        Spacer(Modifier.height(8.dp))
                        Text(event.title, color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
                        if (event.time.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            InfoRow(Icons.Outlined.CalendarToday, event.time, colors.textMuted)
                        }
                        if (event.venue.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            InfoRow(Icons.Outlined.LocationOn, event.venue, colors.textMuted)
                        }

                        // Real counts (events.registeredCount never changes, and
                        // "Attendees" used to count absent students too).
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatTile(
                                value = vm.presentCount.toString(),
                                label = "Present",
                                icon = Icons.Outlined.CheckCircleOutline,
                                modifier = Modifier.weight(1f)
                            )
                            StatTile(
                                value = vm.registrations.size.toString(),
                                label = "Registered",
                                icon = Icons.Outlined.Groups,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                    }

                    // Same pill chips the Student dashboard uses for categories.
                    ChipRow(
                        options = EventManageTab.entries.map { it.label },
                        selected = selectedTab.label,
                        onSelect = { label -> selectedTab = EventManageTab.entries.first { it.label == label } },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )

                    Spacer(Modifier.height(12.dp))

                    // Each tab scrolls on its own inside the remaining space (they use
                    // LazyColumn, which can't sit inside a scrolling Column).
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            EventManageTab.REGISTRATIONS -> RegistrationsTab(vm)
                            EventManageTab.ATTENDANCE -> AttendanceTab(vm)
                            EventManageTab.CERTIFICATES -> CertificatesTab(vm)
                            EventManageTab.REVIEWS -> ReviewsTab(vm)
                            EventManageTab.MEDIA -> PostEventMediaTab(vm)
                        }
                    }
                }
            }
        }
    }
}
