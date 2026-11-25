package com.eventsphere.app.screens.organizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.InitialAvatar
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.SecondaryButton
import com.eventsphere.app.ui.components.TagBadge
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.SuccessGreen
import com.eventsphere.app.viewmodel.OrgEventManageViewModel

@Composable
fun CertificatesTab(
    vm: OrgEventManageViewModel
) {
    val colors = LocalAppColors.current

    val presentStudents =
        vm.registrations.filter { registration ->
            vm.attendance.any {
                it.studentId == registration.studentId &&
                    it.status == "present"
            }
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "Present students eligible for certificates",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (presentStudents.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = "No eligible students yet",
                    message = "Mark attendance first to see eligible students here"
                )
            }
        }

        items(presentStudents) { registration ->
            val issued = vm.certificates.any { it.studentId == registration.studentId }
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
                if (issued) {
                    TagBadge(text = "ISSUED", color = SuccessGreen)
                } else {
                    SecondaryButton(
                        text = "Issue certificate",
                        onClick = { vm.issueCertificate(registration.studentId) }
                    )
                }
            }
        }
    }
}
