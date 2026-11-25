package com.eventsphere.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eventsphere.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Screen 01 — Home / Choose Account. Entry point to all three portals:
 * Student, Organizer, and Teacher/Admin.
 */
@Composable
fun HomeScreen(
    onStudentLogin: () -> Unit,
    onStudentRegister: () -> Unit,
    onOrganizerLogin: () -> Unit,
    onOrganizerRegister: () -> Unit,
    onTeacherLogin: () -> Unit
) {
    // No bottom navigation bar here: nothing is signed in yet, so the tabs it used
    // to show (Home/Explore/Saved/Profile) had no destination and every tap was a
    // dead end. The role cards are the only real navigation on this screen.
    // Teacher/Admin accounts can't be self-registered, so "Faculty access" explains
    // how to get one instead of opening a sign-up form.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun announceFacultyAccess() {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Teacher / Admin accounts are issued by the university. Use Log in with the credentials you were given.")
        }
    }

    Scaffold(
        containerColor = BackgroundLight,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Three role cards plus the hero overflow a short screen (and any
                // screen at a large system font size) without this.
                .verticalScroll(rememberScrollState())
        ) {
            HeroBanner()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "Choose your account",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                RoleCard(
                    initial = "S",
                    accent = StudentAccent,
                    roleName = "STUDENT",
                    description = "Discover and join events",
                    loginLabel = "Log in",
                    actionLabel = "Register",
                    onLoginClick = onStudentLogin,
                    onActionClick = onStudentRegister
                )
                Spacer(Modifier.height(12.dp))
                RoleCard(
                    initial = "O",
                    accent = OrganizerAccent,
                    roleName = "ORGANIZER",
                    description = "Create and manage club events",
                    loginLabel = "Log in",
                    actionLabel = "Create account",
                    onLoginClick = onOrganizerLogin,
                    onActionClick = onOrganizerRegister
                )
                Spacer(Modifier.height(12.dp))
                RoleCard(
                    initial = "T",
                    accent = TeacherAccent,
                    roleName = "TEACHER / ADMIN",
                    description = "Approve and manage campus activity",
                    loginLabel = "Log in",
                    actionLabel = "Faculty access",
                    onLoginClick = onTeacherLogin,
                    onActionClick = { announceFacultyAccess() }
                )

                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "University ID / Roll Number authentication",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeroBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp)
            .background(
                Brush.verticalGradient(listOf(NavyDark, NavyDark.copy(alpha = 0.92f)))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row {
                Text("Event", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text("Sphere", color = IndigoPrimary, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            Text(
                text = "CAMPUS EVENTS",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Find your people.\nFind your next event.",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 28.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Discover clubs, events, and student experiences across campus.",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun RoleCard(
    initial: String,
    accent: Color,
    roleName: String,
    description: String,
    loginLabel: String,
    actionLabel: String,
    onLoginClick: () -> Unit,
    onActionClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(initial, color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        roleName,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // The label color is fixed because this card is always white: from the
                // theme, "Log in" came out faint grey in dark mode.
                OutlinedButton(
                    onClick = onLoginClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                    modifier = Modifier.weight(1f)
                ) { Text(loginLabel) }
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier.weight(1f)
                ) { Text(actionLabel, color = Color.White) }
            }
        }
    }
}
