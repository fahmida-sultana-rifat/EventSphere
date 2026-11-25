package com.eventsphere.app.screens.organizer

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.eventsphere.app.model.parseEventCoordinates
import com.eventsphere.app.model.splitPastedCoordinates
import com.eventsphere.app.ui.components.EventLocationMap
import com.eventsphere.app.ui.components.LabeledTextField
import com.eventsphere.app.ui.components.PortalTopBar
import com.eventsphere.app.ui.components.PrimaryButton
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.viewmodel.OrganizerViewModel

/**
 * Create a new event, or edit one when [eventId] is set. Both submit to Teacher/Admin
 * approval; saving an edit sends the event back to "pending".
 */
@Composable
fun CreateEventScreen(
    vm: OrganizerViewModel,
    eventId: String? = null,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = LocalAppColors.current
    val isEditing = eventId != null

    LaunchedEffect(eventId) { vm.startEditing(eventId) }

    // Saveable so a rotation or trip to the image picker doesn't wipe the form.
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var venue by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var regLimit by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    var bannerUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var prefilled by rememberSaveable { mutableStateOf(false) }

    // Fill the form once from the event being edited.
    val editing = vm.editingEvent
    LaunchedEffect(editing) {
        if (isEditing && editing != null && editing.eventId == eventId && !prefilled) {
            title = editing.title
            description = editing.description
            category = editing.category
            venue = editing.venue
            time = editing.time.ifBlank { editing.dateLabel }
            regLimit = editing.registrationLimit.takeIf { it > 0 }?.toString()
                ?: editing.capacity.takeIf { it > 0 }?.toString().orEmpty()
            latitude = editing.latitude?.toString().orEmpty()
            longitude = editing.longitude?.toString().orEmpty()
            prefilled = true
        }
    }
    val existingBannerUrl =
        if (isEditing && editing != null) editing.bannerUrl.ifBlank { editing.imageUrl } else ""

    val pickBanner =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            // Cancelling the picker returns null; keep the banner already chosen.
            if (uri != null) bannerUri = uri
        }

    fun launchPicker() {
        pickBanner.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            PortalTopBar(
                title = if (isEditing) "Edit event" else "Create event",
                onBack = onCancel
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Text(
                if (isEditing) {
                    "Saving sends this event back to Teacher/Admin for approval. " +
                        "Students won't see it until it's approved again."
                } else {
                    "This information will be sent for Teacher/Admin approval"
                },
                color = colors.textMuted,
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(16.dp))

            // Banner picker, styled like the Student event detail's hero area.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.cardAlt)
                    .clickable { launchPicker() },
                contentAlignment = Alignment.Center
            ) {
                if (bannerUri != null || existingBannerUrl.isNotBlank()) {
                    AsyncImage(
                        model = bannerUri ?: existingBannerUrl,
                        contentDescription = "Banner preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    TextButton(
                        onClick = { launchPicker() },
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Text("Change", color = IndigoPrimary)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Upload event banner", color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            LabeledTextField(
                label = "Event title",
                value = title,
                onValueChange = { title = it },
                placeholder = "Give your event a name",
                leadingIcon = Icons.Outlined.Title,
                colors = colors,
                capitalization = KeyboardCapitalization.Sentences
            )
            Spacer(Modifier.height(14.dp))
            LabeledTextField(
                label = "Description",
                value = description,
                onValueChange = { description = it },
                placeholder = "What should students know?",
                colors = colors,
                singleLine = false,
                minLines = 3,
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Default
            )
            Spacer(Modifier.height(14.dp))
            LabeledTextField(
                label = "Category",
                value = category,
                onValueChange = { category = it },
                placeholder = "e.g. Workshops, Sports, Culture, Career",
                leadingIcon = Icons.Outlined.Category,
                colors = colors,
                supportingText = "Leave blank for General"
            )
            Spacer(Modifier.height(14.dp))
            LabeledTextField(
                label = "Venue",
                value = venue,
                onValueChange = { venue = it },
                placeholder = "Where is it happening?",
                leadingIcon = Icons.Outlined.LocationOn,
                colors = colors
            )
            Spacer(Modifier.height(14.dp))
            // Optional map pin. Pasting Google Maps' "lat, lng" into either field fills both.
            fun onCoordinateChange(value: String, set: (String) -> Unit) {
                val pasted = splitPastedCoordinates(value)
                if (pasted != null) {
                    latitude = pasted.first
                    longitude = pasted.second
                } else {
                    set(value)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LabeledTextField(
                    label = "Latitude",
                    value = latitude,
                    onValueChange = { onCoordinateChange(it) { v -> latitude = v } },
                    placeholder = "23.8103",
                    keyboardType = KeyboardType.Decimal,
                    colors = colors,
                    modifier = Modifier.weight(1f)
                )
                LabeledTextField(
                    label = "Longitude",
                    value = longitude,
                    onValueChange = { onCoordinateChange(it) { v -> longitude = v } },
                    placeholder = "90.4125",
                    keyboardType = KeyboardType.Decimal,
                    colors = colors,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                "Optional: shows the venue on a map for students. In Google Maps, press and " +
                    "hold the venue, copy the numbers that appear and paste them here.",
                color = colors.textMuted,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
            // Live preview, so a mistyped number is caught before the event is submitted.
            val pin = runCatching { parseEventCoordinates(latitude, longitude) }.getOrNull()
            if (pin != null) {
                Spacer(Modifier.height(10.dp))
                EventLocationMap(
                    latitude = pin.first,
                    longitude = pin.second,
                    label = venue.ifBlank { "Event venue" },
                    height = 160.dp
                )
            }
            Spacer(Modifier.height(14.dp))
            LabeledTextField(
                label = "Time",
                value = time,
                onValueChange = { time = it },
                placeholder = "e.g. Aug 28, 2026 - 10:00 AM",
                leadingIcon = Icons.Outlined.AccessTime,
                colors = colors,
                capitalization = KeyboardCapitalization.None
            )
            Spacer(Modifier.height(14.dp))
            LabeledTextField(
                label = "Registration limit",
                value = regLimit,
                onValueChange = { regLimit = it },
                placeholder = "0 for no limit",
                leadingIcon = Icons.Outlined.Groups,
                keyboardType = KeyboardType.Number,
                colors = colors,
                imeAction = ImeAction.Done
            )

            vm.errorMessage?.let {
                Text(
                    it,
                    color = colors.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            PrimaryButton(
                text = if (isEditing) "Save and resubmit for approval" else "Submit Event for Approval",
                loading = vm.isSaving,
                // Editing waits for the event to load so an empty form can't overwrite it.
                enabled = !isEditing || prefilled,
                onClick = {
                    vm.saveEvent(
                        eventId = eventId,
                        title = title,
                        description = description,
                        category = category,
                        venue = venue,
                        time = time,
                        limit = regLimit,
                        latitude = latitude,
                        longitude = longitude,
                        bannerUri = bannerUri,
                        onDone = onDone
                    )
                }
            )

            TextButton(
                onClick = onCancel,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Cancel", color = IndigoPrimary)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
