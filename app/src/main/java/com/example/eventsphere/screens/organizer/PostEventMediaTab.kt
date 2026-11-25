package com.eventsphere.app.screens.organizer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.OrgEventManageViewModel

@Composable
fun PostEventMediaTab(
    vm: OrgEventManageViewModel
) {
    val colors = LocalAppColors.current
    val event = vm.event ?: return

    var mediaUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var caption by remember {
        mutableStateOf(
            event.postEventCaption
        )
    }

    var published by remember {
        mutableStateOf(false)
    }

    val pickMedia =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            // Cancelling the picker returns null; keep the photo already chosen.
            if (uri != null) mediaUri = uri
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // Scrolls within its tab so the caption field and Publish button stay
            // reachable above the keyboard.
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
    ) {
        Text("Post-event update", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))

        val previewModel = mediaUri ?: event.postEventMediaUrl.ifBlank { null }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.cardAlt)
                .clickable { pickMedia.launch("image/*") },
            contentAlignment = Alignment.Center
        ) {
            if (previewModel != null) {
                AsyncImage(
                    model = previewModel,
                    contentDescription = "Event media preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                TextButton(
                    onClick = { pickMedia.launch("image/*") },
                    modifier = Modifier.align(Alignment.BottomEnd)
                ) {
                    Text("Change", color = IndigoPrimary)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Upload photo", color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        LabeledTextField(
            label = "Organizer caption",
            value = caption,
            onValueChange = { caption = it },
            placeholder = "Add organizer caption...",
            colors = colors,
            singleLine = false,
            minLines = 2,
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Default
        )

        Spacer(Modifier.height(16.dp))

        PrimaryButton(
            text = "Publish update",
            loading = vm.isPublishing,
            enabled = mediaUri != null,
            onClick = {
                mediaUri?.let {
                    vm.addPostEventMedia(it, caption) {
                        published = true
                        // The preview now shows the uploaded photo (the refreshed event's
                        // URL). Keeping the local pick left Publish enabled, so a second
                        // tap uploaded the same photo again.
                        mediaUri = null
                    }
                }
            }
        )

        if (published) {
            Text(
                "Post-event update published.",
                color = colors.success,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
