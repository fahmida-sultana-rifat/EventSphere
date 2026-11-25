package com.eventsphere.app.screens.organizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.PortalHero
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.components.RoleBadge
import com.eventsphere.app.ui.theme.*
import com.eventsphere.app.viewmodel.OrganizerAuthViewModel

/** Organizer sign-up, laid out like the Student registration with the Organizer role pill. */
@Composable
fun OrganizerRegisterScreen(
    onBack: () -> Unit,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit,
    vm: OrganizerAuthViewModel = viewModel()
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var clubName by remember { mutableStateOf("") }
    var teacherCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    fun submit() = vm.register(name, email, clubName, teacherCode, password, onRegisterSuccess)

    // Leaving while signing in would cancel the role check but not the Firebase sign-in
    // itself, leaving the account signed in behind the Home screen. Back waits instead.
    BackHandler(enabled = vm.isLoading) {}

    Scaffold(containerColor = BackgroundLight) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Five fields plus the header don't fit above the keyboard; without this
                // the Create account button was unreachable while typing.
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            PortalHero(
                roleLabel = "ORGANIZER",
                roleColor = OrganizerAccent,
                title = "Create club\nworkspace",
                subtitle = "Give your community a place to gather",
                onBack = { if (!vm.isLoading) onBack() },
                height = 190.dp,
                titleLineHeight = 27.sp
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                LabeledTextField(
                    label = "Organization email",
                    value = email,
                    onValueChange = { email = it },
                    placeholder = "Enter your university email",
                    leadingIcon = Icons.Outlined.Email,
                    keyboardType = KeyboardType.Email
                )
                Spacer(Modifier.height(14.dp))
                LabeledTextField(
                    label = "Club name",
                    value = clubName,
                    onValueChange = {
                        clubName = it
                        name = it // Keep name synchronized with clubName so the repository receives it correctly
                    },
                    placeholder = "Enter your club's name",
                    leadingIcon = Icons.Outlined.Groups
                )
                Spacer(Modifier.height(14.dp))
                LabeledTextField(
                    label = "Teacher Code",
                    value = teacherCode,
                    onValueChange = { teacherCode = it },
                    placeholder = "e.g. T102",
                    leadingIcon = Icons.Outlined.Fingerprint,
                    capitalization = KeyboardCapitalization.Characters,
                    supportingText = "The code of the teacher your club reports to"
                )
                Spacer(Modifier.height(14.dp))
                LabeledTextField(
                    label = "Password",
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Create a strong password",
                    leadingIcon = Icons.Outlined.Lock,
                    isPassword = true,
                    supportingText = "At least 6 characters",
                    imeAction = ImeAction.Done,
                    onImeAction = { submit() }
                )

                vm.errorMessage?.let {
                    Text(
                        text = it,
                        color = ErrorRed,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                Spacer(Modifier.height(20.dp))
                PrimaryButton(
                    text = "Create account",
                    loading = vm.isLoading,
                    enabled = email.isNotBlank() && clubName.isNotBlank() &&
                        teacherCode.isNotBlank() && password.isNotBlank(),
                    onClick = { submit() }
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Already registered? ", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Log in",
                        color = IndigoPrimary,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onNavigateToLogin() }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))
                RoleBadge(roleName = "Organizer", roleColor = OrganizerAccent)
            }
        }
    }
}
