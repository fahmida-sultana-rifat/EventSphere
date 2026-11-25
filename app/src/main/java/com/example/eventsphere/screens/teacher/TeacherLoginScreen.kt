package com.eventsphere.app.screens.teacher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.PortalHero
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.theme.*
import com.eventsphere.app.viewmodel.TeacherAuthViewModel

/**
 * Teacher / Admin sign-in, laid out like the Student and Organizer logins with the
 * Teacher/Admin role pill. Only accounts whose users/{uid}.role is the Teacher/Admin
 * role get through (see FirebaseAuthManager.loginAs). There is no self-service
 * sign-up: Teacher/Admin accounts are issued by the university.
 */
@Composable
fun TeacherLoginScreen(
    onBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    vm: TeacherAuthViewModel = viewModel()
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
                roleLabel = "TEACHER / ADMIN",
                roleColor = TeacherAccent,
                title = "Welcome back",
                subtitle = "Approve and manage campus activity",
                onBack = { if (!vm.isLoading) onBack() }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                LabeledTextField(
                    label = "Faculty email",
                    value = email,
                    onValueChange = { email = it; vm.clearError() },
                    placeholder = "you@university.edu",
                    leadingIcon = Icons.Outlined.Email,
                    keyboardType = KeyboardType.Email
                )
                Spacer(Modifier.height(16.dp))
                LabeledTextField(
                    label = "Password",
                    value = password,
                    onValueChange = { password = it; vm.clearError() },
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
                TextButton(
                    onClick = { vm.sendPasswordReset(email) },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Forgot password?", color = IndigoPrimary)
                }

                vm.resetMessage?.let {
                    Text(
                        it,
                        // A failure used to look the same as "email sent".
                        color = if (vm.resetSucceeded) SuccessGreen else ErrorRed,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }

                Spacer(Modifier.height(8.dp))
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
                        "Teacher / Admin accounts are issued by the university",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
