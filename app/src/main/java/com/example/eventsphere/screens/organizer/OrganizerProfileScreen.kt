package com.eventsphere.app.screens.organizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eventsphere.app.ui.components.ErrorState
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.LogoutDialog
import com.eventsphere.app.ui.components.OrganizerBottomBar
import com.eventsphere.app.ui.components.OrganizerTab
import com.eventsphere.app.ui.components.PageTitle
import com.eventsphere.app.ui.components.ProfileCard
import com.eventsphere.app.ui.components.ProfileInfoRow
import com.eventsphere.app.ui.theme.ErrorRed
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.OrganizerAccent
import com.eventsphere.app.viewmodel.OrganizerViewModel

/**
 * Organizer profile: who is signed in and which club they run, plus log out. Laid out
 * like the Student profile; reads the profile OrganizerViewModel already loads.
 */
@Composable
fun OrganizerProfileScreen(
    vm: OrganizerViewModel,
    onTabSelected: (OrganizerTab) -> Unit,
    onLogout: () -> Unit
) {
    val colors = LocalAppColors.current

    LaunchedEffect(Unit) {
        if (vm.profile == null) vm.loadDashboard()
    }

    var showLogoutConfirm by remember { mutableStateOf(false) }
    val profile = vm.profile

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            OrganizerBottomBar(
                currentTab = OrganizerTab.PROFILE,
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
            Spacer(Modifier.height(20.dp))
            PageTitle("Profile")
            Spacer(Modifier.height(20.dp))

            when {
                vm.isLoading && profile == null -> LoadingState(Modifier.fillMaxWidth().padding(24.dp))

                profile == null -> {
                    ErrorState(
                        title = "Couldn't load your profile",
                        message = vm.loadError ?: "Please check your connection.",
                        onRetry = { vm.loadDashboard() }
                    )
                }

                else -> {
                    ProfileCard(
                        name = vm.organizerName,
                        subtitle = vm.clubName,
                        avatarColor = OrganizerAccent
                    ) {
                        ProfileInfoRow(Icons.Filled.Email, "Email", profile.email.ifBlank { "—" })
                        Spacer(Modifier.height(10.dp))
                        ProfileInfoRow(Icons.Filled.Groups, "Club", profile.clubName.ifBlank { "—" })
                        Spacer(Modifier.height(10.dp))
                        ProfileInfoRow(Icons.Filled.Fingerprint, "Teacher code", profile.teacherCode.ifBlank { "—" })
                        Spacer(Modifier.height(10.dp))
                        ProfileInfoRow(Icons.Filled.Badge, "Role", "Organizer")
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            OutlinedButton(
                onClick = { showLogoutConfirm = true },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Log out")
            }
            Spacer(Modifier.height(16.dp))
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
}
