package com.eventsphere.app.screens.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Badge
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.PortalHero
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.components.RoleBadge
import com.eventsphere.app.ui.theme.*
import com.eventsphere.app.viewmodel.StudentAuthViewModel

/** Screen 03 — Student Registration. */
@Composable
fun StudentRegistrationScreen(
    onBack: () -> Unit,
    onRegisterSuccess: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: StudentAuthViewModel = viewModel()
) {
    var fullName by remember { mutableStateOf("") }
    var universityId by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    val isLoading by viewModel.isLoading
    val errorMessage by viewModel.errorMessage

    fun submit() {
        viewModel.registerStudent(
            fullName, universityId, email, password, confirmPassword
        ) { onRegisterSuccess() }
    }

    // Leaving while signing in would cancel the role check but not the Firebase sign-in
    // itself, leaving the account signed in behind the Home screen. Back waits instead.
    BackHandler(enabled = isLoading) {}

    Scaffold(containerColor = BackgroundLight) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
        ) {
            // The screen took an onBack callback but never rendered a control for it,
            // leaving the system Back gesture as the only way out.
            PortalHero(
                roleLabel = "STUDENT",
                roleColor = IndigoPrimary,
                title = "Create your\nstudent account",
                subtitle = "Join the events shaping campus",
                onBack = { if (!isLoading) onBack() },
                height = 190.dp,
                titleLineHeight = 27.sp
            )

            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                LabeledTextField(
                    label = "Full name",
                    value = fullName,
                    onValueChange = { fullName = it; viewModel.clearError() },
                    placeholder = "Enter your full name",
                    leadingIcon = Icons.Filled.Person
                )
                Spacer(Modifier.height(14.dp))
                LabeledTextField(
                    label = "University ID / Roll Number",
                    value = universityId,
                    onValueChange = { universityId = it; viewModel.clearError() },
                    placeholder = "Enter your ID or roll number",
                    leadingIcon = Icons.Outlined.Badge
                )
                Spacer(Modifier.height(14.dp))
                LabeledTextField(
                    label = "University email",
                    value = email,
                    onValueChange = { email = it; viewModel.clearError() },
                    placeholder = "Enter your university email",
                    leadingIcon = Icons.Outlined.Email,
                    keyboardType = KeyboardType.Email
                )
                Spacer(Modifier.height(14.dp))
                LabeledTextField(
                    label = "Password",
                    value = password,
                    onValueChange = { password = it; viewModel.clearError() },
                    placeholder = "Create a strong password",
                    leadingIcon = Icons.Outlined.Lock,
                    isPassword = true,
                    supportingText = "At least 6 characters"
                )
                Spacer(Modifier.height(14.dp))
                LabeledTextField(
                    label = "Confirm password",
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; viewModel.clearError() },
                    placeholder = "Re-enter your password",
                    leadingIcon = Icons.Outlined.Lock,
                    isPassword = true,
                    imeAction = ImeAction.Done,
                    onImeAction = { submit() },
                    // Flag the mismatch while typing rather than only after a
                    // round trip through the submit button.
                    errorText = if (confirmPassword.isNotEmpty() && confirmPassword != password) {
                        "Passwords do not match."
                    } else null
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
                    text = "Create account",
                    loading = isLoading,
                    enabled = fullName.isNotBlank() && universityId.isNotBlank() &&
                        email.isNotBlank() && password.isNotBlank() && confirmPassword.isNotBlank(),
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
                            // Padding inside the clickable so the tap target covers
                            // the whole link, not just the glyphs.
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
                        "Use your university credentials",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(Modifier.height(16.dp))
                RoleBadge(roleName = "Student", roleColor = IndigoPrimary)
            }
        }
    }
}
