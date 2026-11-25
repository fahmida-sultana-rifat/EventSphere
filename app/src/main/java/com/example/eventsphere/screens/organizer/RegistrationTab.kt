package com.eventsphere.app.screens.organizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.InitialAvatar
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.TagBadge
import com.eventsphere.app.ui.theme.TeacherAccent
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.OrgEventManageViewModel

@Composable
fun RegistrationsTab(
    vm: OrgEventManageViewModel
) {
    val colors = LocalAppColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "${vm.registrations.size} students registered",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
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
            val name = registration.studentName.ifBlank { registration.studentId }
            ListRowCard {
                InitialAvatar(name)
                Spacer(Modifier.width(10.dp))
                Text(
                    name,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TagBadge(
                    text = registration.status.uppercase(),
                    color = if (registration.status == "registered") IndigoPrimary else TeacherAccent
                )
            }
        }
    }
}
