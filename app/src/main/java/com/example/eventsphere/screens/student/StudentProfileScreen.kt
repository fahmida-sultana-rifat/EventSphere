package com.eventsphere.app.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.model.Student
import com.eventsphere.app.ui.components.LogoutDialog
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.PageTitle
import com.eventsphere.app.ui.components.ProfileCard
import com.eventsphere.app.ui.components.ProfileInfoRow
import com.eventsphere.app.ui.components.StudentBottomBar
import com.eventsphere.app.ui.components.StudentTab
import com.eventsphere.app.ui.theme.ErrorRed
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.ThemeMode
import com.eventsphere.app.viewmodel.ProfileViewModel

/**
 * Screen — Student Profile. Shows the signed-in student's info and gives them
 * the Light/Dark theme control the whole app (Dashboard, Explore, Saved, this
 * screen, and Event Detail) reacts to. Logout requires a confirmation dialog.
 */
@Composable
fun StudentProfileScreen(
    currentThemeMode: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit,
    onTabSelected: (StudentTab) -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ProfileViewModel = viewModel()
) {
    val colors = LocalAppColors.current
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.loadProfile() }
    val student by viewModel.student
    val isLoading by viewModel.isLoading
    val errorMessage by viewModel.errorMessage

    Scaffold(
        containerColor = colors.background,
        bottomBar = { StudentBottomBar(currentTab = StudentTab.PROFILE, onTabSelected = onTabSelected) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Needed on short screens and at large system font sizes, where the
                // profile card plus theme selector plus log-out button overflow.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(20.dp))
            PageTitle("Profile")
            Spacer(Modifier.height(20.dp))

            if (isLoading) {
                LoadingState(Modifier.fillMaxWidth().padding(24.dp))
            } else {
                // Falls back to the signed-in account's email so a failed profile
                // fetch still shows who is logged in, rather than a card of dashes.
                ProfileHeaderCard(student = student, fallbackEmail = viewModel.authEmail)
                if (errorMessage != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Couldn't refresh your profile.",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Retry",
                            color = IndigoPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.loadProfile() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Appearance", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text(
                "Applies across every screen and is remembered on this device",
                color = colors.textMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(10.dp))
            ThemeSelector(currentThemeMode = currentThemeMode, onThemeSelected = onThemeSelected)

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
            destination = "your Student dashboard",
            onConfirm = {
                showLogoutConfirm = false
                // AppNavigation's endSession signs out and returns to Home.
                onLoggedOut()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }
}

@Composable
private fun ProfileHeaderCard(student: Student?, fallbackEmail: String?) {
    // The avatar initial used "S" whenever the name was blank; "Student" gives the same.
    ProfileCard(
        name = student?.fullName?.takeIf { it.isNotBlank() } ?: "Student",
        subtitle = student?.university?.takeIf { it.isNotBlank() } ?: "EventSphere Student"
    ) {
        ProfileInfoRow(Icons.Filled.Badge, "University ID", student?.universityId?.ifBlank { "—" } ?: "—")
        Spacer(Modifier.height(10.dp))
        ProfileInfoRow(
            Icons.Filled.Email,
            "Email",
            student?.email?.takeIf { it.isNotBlank() } ?: fallbackEmail ?: "—"
        )
        Spacer(Modifier.height(10.dp))
        ProfileInfoRow(Icons.Filled.School, "Role", "Student")
    }
}

@Composable
private fun ThemeSelector(currentThemeMode: ThemeMode, onThemeSelected: (ThemeMode) -> Unit) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .padding(6.dp)
    ) {
        ThemeOptionChip(
            label = "Light",
            icon = Icons.Filled.LightMode,
            selected = currentThemeMode == ThemeMode.LIGHT,
            onClick = { onThemeSelected(ThemeMode.LIGHT) },
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        ThemeOptionChip(
            label = "Dark",
            icon = Icons.Filled.DarkMode,
            selected = currentThemeMode == ThemeMode.DARK,
            onClick = { onThemeSelected(ThemeMode.DARK) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ThemeOptionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        // Modifier order matters: padding used to be applied *before* clickable, so
        // the touchable area excluded it and only the ~16dp icon row responded to a
        // tap. clickable now wraps the padding, and a 48dp minimum gives it the
        // standard accessible target size. `selectable` also tells screen readers
        // this is a two-option choice rather than a plain button.
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) IndigoPrimary else Color.Transparent)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .heightIn(min = 48.dp)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) Color.White else colors.textMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            color = if (selected) Color.White else colors.textMuted,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
