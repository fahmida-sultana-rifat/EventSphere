package com.eventsphere.app.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.eventsphere.app.model.UserRole
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.SessionViewModel

/**
 * Wraps every portal destination: [content] is shown only when the signed-in account
 * has [required]. Otherwise (signed out, or another role's account, e.g. after a
 * process restore) [onDenied] runs, which ends the session and returns to Home.
 */
@Composable
fun RoleGuard(
    required: UserRole,
    session: SessionViewModel,
    onDenied: () -> Unit,
    content: @Composable () -> Unit
) {
    var granted by remember { mutableStateOf(session.cachedRole() == required) }

    if (granted) {
        content()
        return
    }

    LaunchedEffect(required) {
        if (session.resolveRole() == required) granted = true else onDenied()
    }
    // The portals' own background and spinner, not Material's default surface.
    LoadingState(Modifier.fillMaxSize().background(LocalAppColors.current.background))
}
