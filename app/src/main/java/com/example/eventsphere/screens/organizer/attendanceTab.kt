package com.eventsphere.app.screens.organizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.InitialAvatar
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.SelectableChip
import com.eventsphere.app.ui.components.StatTile
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.OrgEventManageViewModel

private val ATTENDANCE_STATUSES = listOf("present", "late", "absent")

@Composable
fun AttendanceTab(
    vm: OrgEventManageViewModel
) {
    val colors = LocalAppColors.current
    val presentCount = vm.presentCount

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    value = vm.registrations.size.toString(),
                    label = "Registered",
                    icon = Icons.Outlined.Groups,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = presentCount.toString(),
                    label = "Present",
                    icon = Icons.Outlined.CheckCircleOutline,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    value = if (vm.registrations.isNotEmpty()) {
                        "${presentCount * 100 / vm.registrations.size}%"
                    } else {
                        "0%"
                    },
                    label = "Rate",
                    icon = Icons.Outlined.Insights,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (vm.registrations.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Groups,
                    title = "No registrations yet",
                    message = "Students appear here once they register for this event"
                )
            }
        }

        items(vm.registrations) { registration ->
            val currentStatus =
                vm.attendance.find {
                    it.studentId == registration.studentId
                }?.status ?: "absent"
            val name = registration.studentName.ifBlank { registration.studentId }

            ListRowCard {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InitialAvatar(name)
                        Spacer(Modifier.width(10.dp))
                        Text(name, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ATTENDANCE_STATUSES.forEach { status ->
                            SelectableChip(
                                label = status.replaceFirstChar { it.uppercase() },
                                selected = currentStatus == status,
                                onClick = { vm.markAttendance(registration.studentId, status) },
                                unselectedColor = colors.cardAlt
                            )
                        }
                    }
                }
            }
        }
    }
}
