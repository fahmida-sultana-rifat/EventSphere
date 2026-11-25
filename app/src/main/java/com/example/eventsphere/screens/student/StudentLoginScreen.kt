package com.eventsphere.app.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.PortalHero
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.theme.*
import com.eventsphere.app.viewmodel.StudentAuthViewModel

/**
 * Screen 02 — Student Login.
 * NOTE: Firebase Authentication requires an email identifier. The screenshot's
 * "University ID / Roll Number" field is kept visually, but functions as the
 * account email for this MVP (see StudentAuthViewModel doc comment). Teammates
 * can extend FirestoreManager to resolve a University ID to its email first.
 */
@Composable
fun StudentLoginScreen(
    onBack: () -> Unit,
    onLoginSuccess: () -> Unit,
    onNavigateToRegister: () -> Unit,
    viewModel: StudentAuthViewModel = viewModel()
) {
    var universityId by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }

    val isLoading by viewModel.isLoading
    val errorMessage by viewModel.errorMessage
    val resetStatus by viewModel.resetStatusMessage
    val resetSucceeded by viewModel.resetSucceeded
    val isSendingReset by viewModel.isSendingReset

    // Leaving while signing in would cancel the role check but not the Firebase sign-in
    // itself, leaving the account signed in behind the Home screen. Back waits instead.
    BackHandler(enabled = isLoading) {}

    Scaffold(containerColor = BackgroundLight) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Without these the on-screen keyboard covered the "Log in" button
                // and there was no way to scroll it back into view.
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            PortalHero(
                roleLabel = "STUDENT",
                roleColor = IndigoPrimary,
                title = "Welcome back",
                subtitle = "Find your next campus experience",
                onBack = { if (!isLoading) onBack() }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                LabeledTextField(
                    label = "University ID / Roll Number",
                    value = universityId,
                    onValueChange = { universityId = it; viewModel.clearError() },
                    // Firebase Auth signs in by email, so this is what the field
                    // actually accepts — saying "university ID" and then rejecting
                    // one was the single most confusing thing on this screen.
                    placeholder = "you@university.edu",
                    supportingText = "Sign in with the university email you registered with",
                    leadingIcon = Icons.Outlined.Badge,
                    keyboardType = KeyboardType.Email
                )
                Spacer(Modifier.height(16.dp))
                LabeledTextField(
                    label = "Password",
                    value = password,
                    onValueChange = { password = it; viewModel.clearError() },
                    placeholder = "Enter your password",
                    leadingIcon = Icons.Outlined.Lock,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    onImeAction = { viewModel.loginStudent(universityId, password, onLoginSuccess) }
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = ErrorRed,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }

                Spacer(Modifier.height(20.dp))
                PrimaryButton(
                    text = "Log in",
                    loading = isLoading,
                    enabled = universityId.isNotBlank() && password.isNotBlank(),
                    onClick = { viewModel.loginStudent(universityId, password, onLoginSuccess) }
                )

                Spacer(Modifier.height(12.dp))
                TextButton(
                    // Carry over whatever they already typed instead of making them retype it.
                    onClick = { resetEmail = universityId.trim(); viewModel.clearResetStatus(); showResetDialog = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Forgot password?", color = IndigoPrimary)
                }

                Spacer(Modifier.height(8.dp))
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
                        text = "Register as Student",
                        color = IndigoPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onNavigateToRegister() }
                            // Padding inside the clickable so the tap target covers
                            // the whole link, not just the glyphs.
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset password") },
            text = {
                Column {
                    Text(
                        "Enter your university email and we'll send you a reset link.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it; viewModel.clearResetStatus() },
                        placeholder = { Text("you@university.edu") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (resetStatus != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            resetStatus ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            // Failures used to be shown in the same indigo as a
                            // success, so "no account found" read like "email sent".
                            color = if (resetSucceeded) SuccessGreen else ErrorRed
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.sendPasswordReset(resetEmail) },
                    enabled = !isSendingReset && !resetSucceeded
                ) {
                    Text(
                        if (resetSucceeded) "Sent" else "Send reset link",
                        color = if (isSendingReset || resetSucceeded) TextMuted else IndigoPrimary
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(if (resetSucceeded) "Done" else "Close")
                }
            }
        )
    }
}
