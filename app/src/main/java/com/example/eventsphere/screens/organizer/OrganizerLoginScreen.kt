package com.eventsphere.app.screens.organizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.PortalHero
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.theme.*
import com.eventsphere.app.viewmodel.OrganizerAuthViewModel

/** Organizer sign-in, laid out like the Student login with the Organizer role pill. */
@Composable
fun OrganizerLoginScreen(
    onBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    vm: OrganizerAuthViewModel = viewModel()
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    fun submit() = vm.login(email, password, onLoginSuccess)

    // Leaving while signing in would cancel the role check but not the Firebase sign-in
    // itself, leaving the account signed in behind the Home screen. Back waits instead.
    BackHandler(enabled = vm.isLoading) {}

    Scaffold(containerColor = BackgroundLight) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Keeps the Log in button reachable above the keyboard.
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            PortalHero(
                roleLabel = "ORGANIZER",
                roleColor = OrganizerAccent,
                title = "Welcome, organizer",
                subtitle = "Create and manage club events",
                onBack = { if (!vm.isLoading) onBack() }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                LabeledTextField(
                    label = "University email",
                    value = email,
                    onValueChange = { email = it },
                    placeholder = "you@university.edu",
                    leadingIcon = Icons.Outlined.Email,
                    keyboardType = KeyboardType.Email
                )
                Spacer(Modifier.height(16.dp))
                LabeledTextField(
                    label = "Password",
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Enter your password",
                    leadingIcon = Icons.Outlined.Lock,
                    isPassword = true,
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
                    text = "Log in",
                    loading = vm.isLoading,
                    enabled = email.isNotBlank() && password.isNotBlank(),
                    onClick = { submit() }
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.PersonAdd,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("New here? ", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Create an organizer account",
                        color = IndigoPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onNavigateToRegister() }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Organizer access is linked to an assigned club",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
