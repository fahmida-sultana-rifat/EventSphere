package com.eventsphere.app.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.model.EventModel
import com.eventsphere.app.ui.components.ChipRow
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.MetaLine
import com.eventsphere.app.ui.components.PageTitle
import com.eventsphere.app.ui.components.RowThumbnail
import com.eventsphere.app.ui.components.StudentBottomBar
import com.eventsphere.app.ui.components.StudentTab
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.ExploreViewModel
import kotlinx.coroutines.delay

/**
 * Explore tab — lets the student browse and search every campus event, not
 * just the "for you" picks on the Dashboard. Backed live by
 * FirestoreManager.searchEvents(category, query) via ExploreViewModel, with
 * a short debounce on the search box so it doesn't query on every keystroke.
 */
@Composable
fun StudentExploreScreen(
    onOpenEvent: (String) -> Unit,
    onTabSelected: (StudentTab) -> Unit,
    viewModel: ExploreViewModel = viewModel()
) {
    val colors = LocalAppColors.current
    val focusManager = LocalFocusManager.current
    // Saveable so opening an event and coming Back keeps the search and category
    // instead of resetting to "All" and re-running the query.
    var query by rememberSaveable { mutableStateOf("") }
    val categories = listOf("All", "Workshops", "Sports", "Culture", "Career")
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    val isLoading by viewModel.isLoading
    val loadError by viewModel.loadError
    val actionMessage by viewModel.actionMessage

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }
    val events by viewModel.events
    val savedEventIds by viewModel.savedEventIds

    LaunchedEffect(Unit) { viewModel.loadSavedIds() }

    // Debounce: wait 350ms after the student stops typing before hitting Firestore.
    // This also runs on first composition, so it covers the initial load — the
    // separate initial search() this used to do just fired a duplicate query.
    LaunchedEffect(query, selectedCategory) {
        if (query.isNotEmpty()) delay(350)
        viewModel.search(selectedCategory, query)
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { StudentBottomBar(currentTab = StudentTab.EXPLORE, onTabSelected = onTabSelected) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                // Keeps the results list above the on-screen keyboard while searching.
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            PageTitle("Explore", "Discover clubs, events, and student experiences")

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search events, venues, clubs") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.textMuted) },
                trailingIcon = {
                    // Clearing a search by 20 taps of backspace was the only option.
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search", tint = colors.textMuted)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = IndigoPrimary,
                    unfocusedBorderColor = colors.border,
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            ChipRow(categories, selectedCategory, onSelect = { selectedCategory = it })

            Spacer(Modifier.height(16.dp))

            when {
                isLoading -> LoadingState()
                loadError != null -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Couldn't load events.",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            loadError ?: "",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.search(selectedCategory, query) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                        ) { Text("Try again") }
                    }
                }
                events.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (query.isBlank()) "No events in this category yet." else "No events match \"$query\".",
                            color = colors.textMuted
                        )
                    }
                }
                else -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(events, key = { it.eventId }) { event ->
                            ExploreEventCard(
                                event = event,
                                isSaved = savedEventIds.contains(event.eventId),
                                onClick = { onOpenEvent(event.eventId) },
                                onToggleSave = { viewModel.toggleSaved(event.eventId) }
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
private fun ExploreEventCard(
    event: EventModel,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit
) {
    val colors = LocalAppColors.current
    ListRowCard(onClick = onClick) {
        RowThumbnail(56.dp, imageUrl = event.imageUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(event.title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            MetaLine(Icons.Outlined.CalendarToday, event.dateLabel)
            MetaLine(Icons.Outlined.LocationOn, event.venue)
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
