package com.eventsphere.app.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.model.UpcomingEvent
import com.eventsphere.app.ui.components.ChipRow
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.ErrorState
import com.eventsphere.app.ui.components.GreetingHeader
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.RowThumbnail
import com.eventsphere.app.ui.components.StudentBottomBar
import com.eventsphere.app.ui.components.StudentTab
import com.eventsphere.app.ui.theme.*
import com.eventsphere.app.viewmodel.DashboardViewModel

/**
 * Screen 08 — Student Home Dashboard. Loads the student's profile, the
 * featured event, and "Upcoming for you" from Firestore via DashboardViewModel.
 * Shows a clean empty state until an Organizer has created events, rather than
 * hardcoded sample data.
 */
@Composable
fun StudentDashboardScreen(
    onOpenEvent: (String) -> Unit,
    onTabSelected: (StudentTab) -> Unit,
    viewModel: DashboardViewModel = viewModel()
) {
    val colors = LocalAppColors.current
    val categories = listOf("All", "Workshops", "Sports", "Culture", "Career")
    // Saveable so the chosen chip survives opening an event and coming Back.
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    LaunchedEffect(Unit) { viewModel.loadDashboard() }

    val isLoading by viewModel.isLoading
    val loadError by viewModel.loadError
    val actionMessage by viewModel.actionMessage

    val snackbarHostState = remember { SnackbarHostState() }
    // A failed bookmark is a transient hiccup, not a reason to replace a dashboard
    // full of content with an error screen.
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }
    val student by viewModel.student
    val featuredEvent by viewModel.featuredEvent
    val upcomingEvents by viewModel.upcomingEvents
    val savedEventIds by viewModel.savedEventIds

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { StudentBottomBar(currentTab = StudentTab.HOME, onTabSelected = onTabSelected) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // The dashboard is a plain Column, so anything past the first
                // screenful (featured card + a few events + the saved card) used to
                // be laid out off-screen and unreachable.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            // Was hard-coded to "Good morning" at every hour of the day.
            GreetingHeader(
                name = student?.fullName?.takeIf { it.isNotBlank() }?.substringBefore(" ") ?: "Student",
                subtitle = student?.university?.takeIf { it.isNotBlank() } ?: "EventSphere"
            )

            Spacer(Modifier.height(16.dp))
            SearchBar(onClick = { onTabSelected(StudentTab.EXPLORE) })

            Spacer(Modifier.height(14.dp))
            ChipRow(categories, selectedCategory, onSelect = { selectedCategory = it })

            Spacer(Modifier.height(18.dp))

            when {
                isLoading -> LoadingState()

                loadError != null -> {
                    ErrorState(
                        title = "Couldn't load your dashboard",
                        message = loadError ?: "",
                        onRetry = { viewModel.loadDashboard() }
                    )
                }

                else -> {
                    // The featured card is only relevant to the "All" view; a category
                    // filter that leaves an off-category event pinned on top isn't a filter.
                    if (selectedCategory == "All") {
                        featuredEvent?.let { event ->
                            FeaturedEventCard(event = event, onViewEvent = { onOpenEvent(event.eventId) })
                            Spacer(Modifier.height(20.dp))
                        }
                    }

                    // These chips previously updated state that nothing read, so tapping
                    // one changed the highlight and nothing else.
                    val visibleEvents = if (selectedCategory == "All") {
                        upcomingEvents
                    } else {
                        upcomingEvents.filter { it.category.trim().equals(selectedCategory, ignoreCase = true) }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (selectedCategory == "All") "Upcoming for you" else selectedCategory,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "View all",
                            color = IndigoPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onTabSelected(StudentTab.EXPLORE) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    if (visibleEvents.isEmpty()) {
                        // Previously the heading could sit above nothing at all whenever
                        // a featured event existed but the upcoming list was empty.
                        EmptyState(
                            icon = Icons.Outlined.CalendarToday,
                            title = if (selectedCategory == "All") "No events yet" else "Nothing in $selectedCategory yet",
                            message = if (selectedCategory == "All") {
                                "Check back once clubs on campus start posting events"
                            } else {
                                "Try another category, or browse everything in Explore"
                            }
                        )
                    } else {
                        visibleEvents.forEach { event ->
                            UpcomingEventRow(
                                event = event,
                                isSaved = savedEventIds.contains(event.eventId),
                                onClick = { onOpenEvent(event.eventId) },
                                onToggleSave = { viewModel.toggleSaved(event.eventId) }
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    SavedEventsCard(onClick = { onTabSelected(StudentTab.SAVED) })
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SearchBar(onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .clickable(onClickLabel = "Search events") { onClick() }
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = colors.textMuted)
        Spacer(Modifier.width(10.dp))
        Text("Search events, venues, clubs", color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FeaturedEventCard(event: EventModel, onViewEvent: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // A minimum, not a fixed height: a two-line title or venue used to push the
            // "View event" button out of the card, clipped in half.
            .heightIn(min = 170.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.cardAlt)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
        ) {
            Text(
                "FEATURED THIS WEEK",
                color = IndigoPrimary,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                event.title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            // Date and venue on their own lines: side by side, a long venue wrapped into
            // a narrow column next to the date.
            FeaturedDetail(Icons.Outlined.CalendarToday, event.dateLabel)
            Spacer(Modifier.height(2.dp))
            FeaturedDetail(Icons.Outlined.LocationOn, event.venue)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onViewEvent,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = Color.White)
            ) {
                Text("View event")
            }
        }
    }
}

@Composable
private fun FeaturedDetail(icon: ImageVector, text: String) {
    val colors = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UpcomingEventRow(
    event: UpcomingEvent,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit
) {
    val colors = LocalAppColors.current
    ListRowCard(onClick = onClick) {
        RowThumbnail(54.dp, imageUrl = event.imageUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(event.title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text("${event.dateLabel} - ${event.venue}", color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
        }
        IconButton(onClick = onToggleSave) {
            Icon(
                if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (isSaved) "Unsave event" else "Save event",
                tint = if (isSaved) IndigoPrimary else colors.textMuted
            )
        }
    }
}

@Composable
private fun SavedEventsCard(onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SuccessGreen.copy(alpha = 0.12f))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, tint = SuccessGreen)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Saved events", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text("View your saved events and clubs", color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
