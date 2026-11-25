package com.eventsphere.app.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

/**
 * A still map of an event's venue with a pin at [latitude]/[longitude], drawn from
 * OpenStreetMap tiles (no API key needed). The map itself doesn't pan: a transparent
 * layer on top takes taps, which open Google Maps at the pin, and lets drags through to
 * the scrolling screen around it. Without that layer, a finger that landed on the map
 * dragged the map instead of scrolling the page.
 */
@Composable
fun EventLocationMap(
    latitude: Double,
    longitude: Double,
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(14.dp))
    ) {
        AndroidView(
            factory = { ctx ->
                configureOsmdroid(ctx)
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(false)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    controller.setZoom(17.0)
                    overlays.add(Marker(this).apply {
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        setInfoWindow(null)
                    })
                }
            },
            // Runs on first show and whenever the coordinates change (the organizer's
            // live preview while typing them).
            update = { map ->
                val point = GeoPoint(latitude, longitude)
                map.controller.setCenter(point)
                (map.overlays.firstOrNull { it is Marker } as? Marker)?.apply {
                    position = point
                    title = label
                }
                map.invalidate()
            },
            onRelease = { it.onDetach() },
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClickLabel = "Open in Google Maps") {
                    openInGoogleMaps(context, latitude, longitude)
                }
        )
        // OpenStreetMap's licence asks for this credit wherever its tiles are shown.
        Text(
            "© OpenStreetMap contributors",
            color = Color(0xFF334155),
            fontSize = 9.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .background(Color.White.copy(alpha = 0.8f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

/**
 * Opens the pin in the Google Maps app, or in the browser when the app isn't installed
 * (the maps.google.com link is handled by either).
 */
fun openInGoogleMaps(context: Context, latitude: Double, longitude: Double) {
    val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$latitude,$longitude")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No maps app and no browser: nothing on the phone can show a map.
    }
}

/**
 * OpenStreetMap's tile servers only serve apps that identify themselves: requests sent as
 * osmdroid's default or as the bare package name ("com.example.eventsphere") all came
 * back as an "Access blocked" tile. This descriptive user agent gets real tiles.
 *
 * The tile cache goes in the app's own cache folder, which needs no storage permission.
 * It is "tiles-v2" because the blocked tiles arrived as HTTP 200 and were cached in
 * "tiles" by earlier builds; a fresh folder means they are never shown again.
 */
private fun configureOsmdroid(context: Context) {
    Configuration.getInstance().apply {
        userAgentValue = "EventSphere/1.0 (Premier University student project; Android)"
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(osmdroidBasePath, "tiles-v2")
    }
}
