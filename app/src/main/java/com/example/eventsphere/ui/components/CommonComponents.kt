package com.eventsphere.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import coil.compose.AsyncImage
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eventsphere.app.ui.theme.ErrorRed
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LocalAppColors
import com.eventsphere.app.ui.theme.NavyDark
import com.eventsphere.app.ui.theme.SuccessGreen
import com.eventsphere.app.ui.theme.TeacherAccent
import com.eventsphere.app.ui.theme.TextSecondary
import java.util.Calendar

/*
 * EventSphere's shared UI building blocks. Each one was extracted unchanged from the
 * Student portal (the app's visual reference) so every role renders from the same
 * components instead of restyling its own copies. Portal screens take their colors from
 * LocalAppColors, so these follow the Light/Dark theme.
 */

// ---------- Auth screens ----------

/**
 * Navy header of every login/register screen: back arrow, EventSphere wordmark, role
 * pill in the role's color, title and subtitle.
 */
@Composable
fun PortalHero(
    roleLabel: String,
    roleColor: Color,
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    height: Dp = 200.dp,
    titleLineHeight: TextUnit = TextUnit.Unspecified
) {
    // [height] is a minimum: the header grows with its text. At a fixed height, a title
    // that wrapped (or a larger system font) pushed the bottom-anchored text up under the
    // back arrow, which then drew over the EventSphere wordmark.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .background(Brush.verticalGradient(listOf(NavyDark, NavyDark.copy(alpha = 0.92f)))),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 18.dp)
        ) {
            Row {
                Text("Event", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Sphere", color = IndigoPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Text(
                text = roleLabel,
                color = Color.White,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .padding(top = 6.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(roleColor)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
            Text(
                title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = titleLineHeight
            )
            Text(
                subtitle,
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp
            )
        }
    }
}

/** "Your role is set to <Role>" pill at the bottom of a registration form. */
@Composable
fun RoleBadge(roleName: String, roleColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(roleColor.copy(alpha = 0.08f))
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(roleColor)
        )
        Spacer(Modifier.width(8.dp))
        Text("Your role is set to ", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        Text(roleName, color = roleColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------- Headers and bars ----------

/** Tab-page title: headlineMedium with an optional muted subtitle. */
@Composable
fun PageTitle(title: String, subtitle: String? = null) {
    val colors = LocalAppColors.current
    Text(title, color = colors.textPrimary, style = MaterialTheme.typography.headlineMedium)
    if (subtitle != null) {
        Text(subtitle, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Time-of-day greeting, so a dashboard doesn't say "Good morning" at 11pm. */
fun greetingForNow(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

/**
 * Dashboard header: "<greeting>, <name>", a muted subtitle line, and the round avatar.
 * [actions] sit just before the avatar.
 */
@Composable
fun GreetingHeader(
    name: String,
    subtitle: String,
    avatarColor: Color = IndigoPrimary,
    subtitleIcon: ImageVector = Icons.Outlined.LocationOn,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text("${greetingForNow()}, $name", color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    subtitleIcon,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(subtitle, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(avatarColor),
                contentAlignment = Alignment.Center
            ) {
                Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Top app bar for pushed (non-tab) screens: back arrow, title, optional actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalAppColors.current
    TopAppBar(
        title = { Text(title, color = colors.textPrimary) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background)
    )
}

/**
 * The bottom navigation bar every portal uses: theme bar color, no indicator, indigo
 * selected state, filled icon when selected and outlined when not.
 *
 * [onTabRoot] is false on a screen pushed above its tab (e.g. an Organizer's event
 * management under Dashboard): there, tapping the highlighted tab goes back to it.
 */
@Composable
fun <T> PortalBottomBar(
    tabs: List<T>,
    currentTab: T,
    label: (T) -> String,
    icon: (tab: T, selected: Boolean) -> ImageVector,
    onTabSelected: (T) -> Unit,
    onTabRoot: Boolean = true
) {
    val colors = LocalAppColors.current
    NavigationBar(containerColor = colors.topBar) {
        tabs.forEach { tab ->
            val selected = tab == currentTab
            NavigationBarItem(
                selected = selected,
                // Re-tapping the current tab on its own screen used to re-issue a
                // navigation for no reason. Above the tab's screen it's the way back.
                onClick = { if (!selected || !onTabRoot) onTabSelected(tab) },
                icon = { Icon(icon(tab, selected), contentDescription = null) },
                label = { Text(label(tab)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = IndigoPrimary,
                    selectedTextColor = IndigoPrimary,
                    unselectedIconColor = colors.textMuted,
                    unselectedTextColor = colors.textMuted,
                    indicatorColor = Color.Transparent
                )
            )
        }
    }
}

// ---------- Chips and badges ----------

/** Horizontally scrolling pill chips; the selected one is indigo. */
@Composable
fun ChipRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            SelectableChip(label = option, selected = option == selected, onClick = { onSelect(option) })
        }
    }
}

/** One pill chip, as used in [ChipRow]. */
@Composable
fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = IndigoPrimary,
    // cardAlt when the chip sits on a card, so it doesn't vanish into it.
    unselectedColor: Color = LocalAppColors.current.card
) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) selectedColor else unselectedColor)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            color = if (selected) Color.White else colors.textMuted,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Small uppercase tag, e.g. an event's tag or an approval status. */
@Composable
fun TagBadge(text: String, color: Color = IndigoPrimary) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * An event's approval status as a [TagBadge]: approved (green), pending (amber),
 * rejected (red). Shared by the Organizer and Teacher/Admin portals.
 */
@Composable
fun ApprovalBadge(status: String) {
    val (color, label) = when (status.lowercase()) {
        "approved" -> SuccessGreen to "APPROVED"
        "pending" -> TeacherAccent to "PENDING REVIEW"
        else -> ErrorRed to status.uppercase()
    }
    TagBadge(text = label, color = color)
}

// ---------- Cards and rows ----------

/** The standard list row: card color, 14dp corners, 12dp padding, flat. */
@Composable
fun ListRowCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * The square image at the start of an event row: the event's banner when it has one
 * ([imageUrl]), otherwise the plain placeholder. Banners organizers uploaded used to be
 * shown nowhere, so every row stayed a grey square.
 */
@Composable
fun RowThumbnail(size: Dp = 54.dp, imageUrl: String = "") {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(LocalAppColors.current.cardAlt)
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** A 12dp icon and muted text, for date/venue lines inside a row. */
@Composable
fun MetaLine(icon: ImageVector, text: String) {
    val colors = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
    }
}

/** A 16dp icon and text, for detail lines such as date, venue and capacity. */
@Composable
fun InfoRow(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = tint, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Round avatar with a person's initial, as in the event thread's comment rows. */
@Composable
fun InitialAvatar(
    name: String,
    size: Dp = 34.dp,
    color: Color = IndigoPrimary
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.take(1).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** A small stat card: icon, value and label. */
@Composable
fun StatTile(value: String, label: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .padding(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(8.dp))
        Text(value, color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
        Text(label, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Profile card: avatar, name and subtitle, then [content] (usually [ProfileInfoRow]s). */
@Composable
fun ProfileCard(
    name: String,
    subtitle: String,
    avatarColor: Color = IndigoPrimary,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(52.dp).clip(CircleShape).background(avatarColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    name.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(name, color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(16.dp))
        content()
    }
}

/** A label/value line inside a [ProfileCard]. */
@Composable
fun ProfileInfoRow(icon: ImageVector, label: String, value: String) {
    val colors = LocalAppColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(110.dp))
        Text(value, color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------- Dialogs ----------

/**
 * The log-out confirmation every portal shows; [destination] completes "You'll need to
 * log in again to access ...". Confirming is AppNavigation's endSession, which signs
 * out and returns to Home.
 */
@Composable
fun LogoutDialog(destination: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log out?") },
        text = { Text("You'll need to log in again to access $destination.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Log out", color = ErrorRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ---------- Loading, empty and error states ----------

/** Centered indigo spinner. */
@Composable
fun LoadingState(modifier: Modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp)) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = IndigoPrimary)
    }
}

/** Muted icon, headline and hint, with an optional indigo action button. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
    iconSize: Dp = 40.dp,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(iconSize))
        Spacer(Modifier.height(8.dp))
        Text(title, color = colors.textMuted, style = MaterialTheme.typography.bodyLarge)
        Text(
            message,
            color = colors.textMuted,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
            ) { Text(actionLabel) }
        }
    }
}

/** Shown when something can't load, instead of an empty screen or a crash. */
@Composable
fun ErrorState(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            message,
            color = colors.textMuted,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        SecondaryButton(text = "Try again", onClick = onRetry)
    }
}

/** The small indigo button used for secondary actions ("Try again", "Browse events"). */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
    ) { Text(text) }
}
