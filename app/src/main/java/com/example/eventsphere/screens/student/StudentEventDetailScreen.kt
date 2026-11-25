package com.eventsphere.app.screens.student

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eventsphere.app.model.EventComment
import com.eventsphere.app.model.ReviewModel
import com.eventsphere.app.ui.components.EventLocationMap
import com.eventsphere.app.ui.components.InfoRow
import com.eventsphere.app.ui.components.openInGoogleMaps
import com.eventsphere.app.ui.components.InitialAvatar
import com.eventsphere.app.ui.components.LoadingState
import com.eventsphere.app.ui.components.PortalTopBar
import com.eventsphere.app.ui.components.TagBadge
import com.eventsphere.app.ui.theme.AppColors
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.TeacherAccent
import com.eventsphere.app.viewmodel.EventDetailViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Screen 09 — Student Event and Thread. Fully wired: loads the event, the
 * student's registration/save status, and the comment thread from Firestore
 * via EventDetailViewModel; "Register for event" and posting a comment both
 * write back to Firestore. Colors follow the theme toggle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentEventDetailScreen(
    eventId: String,
    onBack: () -> Unit,
    viewModel: EventDetailViewModel = viewModel()
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    var commentText by remember { mutableStateOf("") }

    LaunchedEffect(eventId) { viewModel.loadEvent(eventId) }

    val isLoading by viewModel.isLoading
    val event by viewModel.event
    val comments by viewModel.comments
    val isRegistered by viewModel.isRegistered
    val registeredCount by viewModel.registeredCount
    val isSaved by viewModel.isSaved
    val loadFailed by viewModel.loadFailed
    val isRegistering by viewModel.isRegistering
    val isPostingComment by viewModel.isPostingComment
    val actionMessage by viewModel.actionMessage
    val reviews by viewModel.reviews
    val myReview by viewModel.myReview
    val isSubmittingReview by viewModel.isSubmittingReview

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    Scaffold(
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            EventTopBar(
                onBack = onBack,
                isSaved = isSaved,
                onToggleSave = { viewModel.toggleSaved(eventId) }
            )
        }
    ) { padding ->
        when {
            isLoading -> LoadingState(Modifier.fillMaxSize().padding(padding))
            event == null -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // "Couldn't be found" and "couldn't be reached" are very
                    // different problems; only one of them is worth retrying.
                    Text(
                        // Also shown for pending or rejected events, which students can't open.
                        if (loadFailed) "Couldn't load this event" else "This event isn't available.",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (loadFailed) {
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { viewModel.loadEvent(eventId) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                        ) { Text("Try again") }
                    }
                }
            }
            else -> {
                val e = event!!
                LazyColumn(
                    // Without imePadding the comment box at the bottom of the thread
                    // sat underneath the keyboard the moment it was focused.
                    modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item { EventHeroImage(colors.cardAlt, imageUrl = e.imageUrl) }

                    item {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                            if (e.tag.isNotBlank()) {
                                TagBadge(e.tag)
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(e.title, color = colors.textPrimary, style = MaterialTheme.typography.headlineMedium)

                            Spacer(Modifier.height(10.dp))
                            InfoRow(Icons.Outlined.CalendarToday, e.dateLabel, colors.textMuted)
                            Spacer(Modifier.height(6.dp))
                            InfoRow(Icons.Outlined.LocationOn, e.venue, colors.textMuted)
                            val count = registeredCount
                            if (e.capacity > 0 && count != null) {
                                Spacer(Modifier.height(6.dp))
                                InfoRow(Icons.Outlined.Groups, "$count / ${e.capacity} registered", colors.textMuted)

                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (count.toFloat() / e.capacity.toFloat()).coerceIn(0f, 1f) },
                                    color = IndigoPrimary,
                                    trackColor = colors.cardAlt,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .height(6.dp)
                                )
                            } else if (e.capacity > 0) {
                                // The count isn't readable, so show the limit rather than
                                // the never-updated stored count ("0 / capacity").
                                Spacer(Modifier.height(6.dp))
                                InfoRow(Icons.Outlined.Groups, "Up to ${e.capacity} students", colors.textMuted)
                            }

                            val isFull = !isRegistered && viewModel.isFull()
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { viewModel.registerForEvent(eventId) },
                                enabled = !isRegistered && !isRegistering && !isFull,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRegistered) colors.cardAlt else IndigoPrimary
                                ),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                if (isRegistering) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        when {
                                            isRegistered -> "You're registered ✓"
                                            isFull -> "Event is full"
                                            else -> "Register for event"
                                        }
                                    )
                                }
                            }

                            if (e.description.isNotBlank()) {
                                Spacer(Modifier.height(20.dp))
                                Text("About this event", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(6.dp))
                                Text(e.description, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                            }

                            val lat = e.latitude
                            val lng = e.longitude
                            if (lat != null && lng != null) {
                                Spacer(Modifier.height(20.dp))
                                Text("Location", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                EventLocationMap(latitude = lat, longitude = lng, label = e.venue)
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { openInGoogleMaps(context, lat, lng) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open in Google Maps")
                                }
                            }

                            Spacer(Modifier.height(24.dp))
                            ReviewsSection(
                                reviews = reviews,
                                myReview = myReview,
                                canReview = isRegistered,
                                isSubmitting = isSubmittingReview,
                                onSubmit = { rating, text -> viewModel.submitReview(eventId, rating, text) },
                                colors = colors
                            )

                            if (e.clubName.isNotBlank()) {
                                Spacer(Modifier.height(20.dp))
                                ThreadRow(
                                    initial = e.clubName.take(1),
                                    title = e.clubName,
                                    subtitle = "Post event photos and organizer updates",
                                    colors = colors
                                )
                            }

                            // The organizer's post-event photo and caption (Media tab).
                            // They were saved on the event but never shown to students.
                            if (e.postEventMediaUrl.isNotBlank() || e.postEventCaption.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                PostEventUpdate(
                                    mediaUrl = e.postEventMediaUrl,
                                    caption = e.postEventCaption,
                                    colors = colors
                                )
                            }

                            Spacer(Modifier.height(24.dp))
                            Text("Event thread", color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    if (comments.isEmpty()) {
                        item {
                            Text(
                                "Be the first to comment.",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }
                    } else {
                        items(comments, key = { it.commentId }) { comment ->
                            CommentRow(comment = comment, colors = colors)
                            Spacer(Modifier.height(14.dp))
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = commentText,
                                onValueChange = { commentText = it },
                                placeholder = { Text("Add a comment...") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (commentText.isNotBlank() && !isPostingComment) {
                                            viewModel.postComment(eventId, commentText) { commentText = "" }
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = IndigoPrimary,
                                    unfocusedBorderColor = colors.border,
                                    focusedContainerColor = colors.card,
                                    unfocusedContainerColor = colors.card,
                                    focusedTextColor = colors.textPrimary,
                                    unfocusedTextColor = colors.textPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            val canSend = commentText.isNotBlank() && !isPostingComment
                            IconButton(
                                onClick = {
                                    // The text is cleared in the callback, so a failed
                                    // post no longer throws away what was typed.
                                    viewModel.postComment(eventId, commentText) { commentText = "" }
                                },
                                enabled = canSend
                            ) {
                                if (isPostingComment) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = IndigoPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Post comment",
                                        // A permanently indigo icon looked tappable
                                        // even with an empty box.
                                        tint = if (canSend) IndigoPrimary else colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventTopBar(onBack: () -> Unit, isSaved: Boolean, onToggleSave: () -> Unit) {
    val colors = LocalAppColors.current
    PortalTopBar(title = "Event details", onBack = onBack) {
        IconButton(onClick = onToggleSave) {
            Icon(
                if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (isSaved) "Unsave event" else "Save event",
                tint = if (isSaved) IndigoPrimary else colors.textPrimary
            )
        }
    }
}

/** The event's banner (uploaded when the organizer created it), over the placeholder. */
@Composable
private fun EventHeroImage(background: Color, imageUrl: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(background)
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Event banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun PostEventUpdate(mediaUrl: String, caption: String, colors: AppColors) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
    ) {
        if (mediaUrl.isNotBlank()) {
            AsyncImage(
                model = mediaUrl,
                contentDescription = "Post-event photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            )
        }
        if (caption.isNotBlank()) {
            Text(
                caption,
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun ThreadRow(initial: String, title: String, subtitle: String, colors: AppColors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(IndigoPrimary),
            contentAlignment = Alignment.Center
        ) {
            Text(initial.uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CommentRow(comment: EventComment, colors: AppColors) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.Top
    ) {
        InitialAvatar(comment.authorName)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row {
                Text(comment.authorName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(6.dp))
                Text(formatRelativeTime(comment.postedAt), color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
            }
            Text(comment.text, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * "Ratings & reviews": the average, the student's own review form (only once they've
 * registered, as firestore.rules requires) and every review of the event.
 */
@Composable
private fun ReviewsSection(
    reviews: List<ReviewModel>,
    myReview: ReviewModel?,
    canReview: Boolean,
    isSubmitting: Boolean,
    onSubmit: (rating: Int, comment: String) -> Unit,
    colors: AppColors
) {
    Text("Ratings & reviews", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(6.dp))
    if (reviews.isEmpty()) {
        Text("No reviews yet.", color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
    } else {
        val average = reviews.map { it.rating }.average()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(String.format(Locale.US, "%.1f", average), color = colors.textPrimary, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.width(10.dp))
            Column {
                StarRow(rating = average.roundToInt(), size = 18.dp, colors = colors)
                Text(
                    if (reviews.size == 1) "1 review" else "${reviews.size} reviews",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    if (canReview) {
        // Restarts from the saved review whenever it changes (loaded, or just saved).
        var rating by remember(myReview) { mutableIntStateOf(myReview?.rating ?: 0) }
        var text by remember(myReview) { mutableStateOf(myReview?.comment.orEmpty()) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.card)
                .padding(16.dp)
        ) {
            Text(
                if (myReview == null) "Rate this event" else "Your review",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            StarPicker(rating = rating, onRatingChange = { rating = it })
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= EventDetailViewModel.MAX_REVIEW_LENGTH) text = it },
                placeholder = { Text("Share what you liked or what could be better (optional)") },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = IndigoPrimary,
                    unfocusedBorderColor = colors.border,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    focusedPlaceholderColor = colors.textMuted,
                    unfocusedPlaceholderColor = colors.textMuted,
                    cursorColor = IndigoPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "${text.length} / ${EventDetailViewModel.MAX_REVIEW_LENGTH}",
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.End).padding(top = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { onSubmit(rating, text) },
                enabled = rating in 1..5 && !isSubmitting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text(if (myReview == null) "Submit review" else "Update review")
                }
            }
        }
    } else {
        Text(
            "Register for this event to rate and review it.",
            color = colors.textMuted,
            style = MaterialTheme.typography.bodyMedium
        )
    }

    if (reviews.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        reviews.forEach { review ->
            ReviewRow(review, isMine = review.reviewId == myReview?.reviewId, colors = colors)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ReviewRow(review: ReviewModel, isMine: Boolean, colors: AppColors) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        InitialAvatar(review.studentName)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isMine) "${review.studentName} (you)" else review.studentName,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.width(6.dp))
                Text(formatRelativeTime(review.updatedAt), color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
            }
            StarRow(rating = review.rating, size = 14.dp, colors = colors)
            if (review.comment.isNotBlank()) {
                Text(review.comment, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Read-only row of five stars, [rating] of them filled. */
@Composable
private fun StarRow(rating: Int, size: Dp, colors: AppColors) {
    Row {
        for (i in 1..5) {
            Icon(
                if (i <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (i <= rating) TeacherAccent else colors.textMuted,
                modifier = Modifier.size(size)
            )
        }
    }
}

/** Five tappable stars; each is a 44dp touch target. */
@Composable
private fun StarPicker(rating: Int, onRatingChange: (Int) -> Unit) {
    Row {
        for (i in 1..5) {
            IconButton(onClick = { onRatingChange(i) }, modifier = Modifier.size(44.dp)) {
                Icon(
                    if (i <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = "$i star" + if (i > 1) "s" else "",
                    tint = if (i <= rating) TeacherAccent else Color(0xFF94A3B8),
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

private fun formatRelativeTime(epochMillis: Long): String {
    val diffMinutes = ((System.currentTimeMillis() - epochMillis) / 60000).coerceAtLeast(0)
    return when {
        diffMinutes < 1 -> "Just now"
        diffMinutes < 60 -> "${diffMinutes}m ago"
        diffMinutes < 1440 -> "${diffMinutes / 60}h ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMillis))
    }
}
