package com.eventsphere.app.screens.organizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.eventsphere.app.ui.components.EmptyState
import com.eventsphere.app.ui.components.ListRowCard
import com.eventsphere.app.ui.components.TagBadge
import com.eventsphere.app.ui.theme.ErrorRed
import com.eventsphere.app.ui.theme.TeacherAccent
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.SuccessGreen
import com.eventsphere.app.viewmodel.OrgEventManageViewModel

@Composable
fun ReviewsTab(
    vm: OrgEventManageViewModel
) {
    val colors = LocalAppColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Reviews & Ratings", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
        }

        if (vm.reviews.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.StarOutline,
                    title = "No reviews yet",
                    message = "Student reviews for this event will appear here"
                )
            }
        }

        items(vm.reviews) { review ->
            ListRowCard {
                Column(modifier = Modifier.weight(1f)) {
                    if (review.studentName.isNotBlank()) {
                        Text(review.studentName, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                    }
                    TagBadge(text = "${review.rating} / 5", color = TeacherAccent)
                    if (review.comment.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(review.comment, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Comments", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
        }

        if (vm.comments.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "No comments yet",
                    message = "Comments students post in the event thread will appear here"
                )
            }
        }

        items(vm.comments) { comment ->
            ListRowCard {
                Column(modifier = Modifier.weight(1f)) {
                    Text(comment.text, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    when (comment.removalStatus) {
                        null -> {
                            TextButton(
                                onClick = { vm.requestCommentRemoval(comment.commentId) },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Request removal", color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        "pending" -> TagBadge(text = "REMOVAL PENDING REVIEW", color = TeacherAccent)
                        "approved" -> TagBadge(text = "REMOVAL APPROVED", color = SuccessGreen)
                        else -> TagBadge(text = "REMOVAL REJECTED", color = ErrorRed)
                    }
                }
            }
        }
    }
}
