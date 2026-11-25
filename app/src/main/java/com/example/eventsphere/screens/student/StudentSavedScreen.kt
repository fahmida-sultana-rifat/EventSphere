package com.eventsphere.app.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.MetaLine
import com.eventsphere.app.ui.components.PageTitle
import com.eventsphere.app.ui.components.RowThumbnail
import com.eventsphere.app.ui.components.StudentBottomBar
import com.eventsphere.app.ui.components.StudentTab
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.SavedViewModel

/**
 * Saved tab — events the student bookmarked, loaded live from Firestore via
 * SavedViewModel. Unsaving removes the row immediately (optimistic update)
 * and confirms the write in the background.
 */
@Composable
fun StudentSavedScreen(
    onOpenEvent: (String) -> Unit,
    onTabSelected: (StudentTab) -> Unit,
    viewModel: SavedViewModel = viewModel()
) {
    val colors = LocalAppColors.current

    LaunchedEffect(Unit) { viewModel.loadSavedEvents() }
    val isLoading by viewModel.isLoading
    val errorMessage by viewModel.errorMessage
    val savedEvents by viewModel.savedEvents

    val snackbarHostState = remember { SnackbarHostState() }
    // Surfaces a failed unsave (which is rolled back in the ViewModel) instead of
    // letting the row silently reappear with no explanation.
    LaunchedEffect(errorMessage) {
        val message = errorMessage
        // A failure with an empty list is a load failure and gets the retry state
        // below; a failure with rows on screen is a failed unsave and gets a snackbar.
        if (message != null && savedEvents.isNotEmpty()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearError()
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { StudentBottomBar(currentTab = StudentTab.SAVED, onTabSelected = onTabSelected) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            PageTitle("Saved events", "Events and clubs you've bookmarked")
            Spacer(Modifier.height(16.dp))

            when {
                isLoading -> LoadingState()
                savedEvents.isEmpty() && errorMessage != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            "Couldn't load your saved events",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.loadSavedEvents() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                        ) { Text("Try again") }
                    }
                }
                savedEvents.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = "No saved events yet",
                        message = "Tap the bookmark icon on any event to save it here",
                        modifier = Modifier.fillMaxSize(),
                        iconSize = 48.dp,
                        actionLabel = "Browse events",
                        onAction = { onTabSelected(StudentTab.EXPLORE) }
                    )
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(savedEvents, key = { it.eventId }) { event ->
                            SavedEventRow(
                                event = event,
                                onClick = { onOpenEvent(event.eventId) },
                                onUnsave = { viewModel.unsave(event.eventId) }
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedEventRow(event: EventModel, onClick: () -> Unit, onUnsave: () -> Unit) {
    val colors = LocalAppColors.current
    ListRowCard(onClick = onClick) {
        RowThumbnail(54.dp, imageUrl = event.imageUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(event.title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            MetaLine(Icons.Outlined.CalendarToday, event.dateLabel)
            MetaLine(Icons.Outlined.LocationOn, event.venue)
        }
        IconButton(onClick = onUnsave) {
            Icon(Icons.Filled.Bookmark, contentDescription = "Remove from saved", tint = IndigoPrimary)
        }
    }
}
