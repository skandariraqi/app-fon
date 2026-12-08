package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.service.CompassMath
import com.example.service.CompassState
import com.example.service.NearbyMosque
import com.example.ui.theme.IslamicGoldPrimary
import com.example.ui.theme.IslamicGreenLight
import com.example.ui.theme.IslamicGreenPrimary
import kotlin.math.*

/**
 * Web Mercator projection helpers for OpenStreetMap slippy tiles (256px tiles).
 */
object OsmMapProjection {
    fun lonToTileX(lon: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom)
        return ((lon + 180.0) / 360.0) * n
    }

    fun latToTileY(lat: Double, zoom: Int): Double {
        val clampedLat = lat.coerceIn(-85.05112878, 85.05112878)
        val latRad = Math.toRadians(clampedLat)
        val n = 2.0.pow(zoom)
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    }

    fun tileXToLon(tileX: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom)
        return tileX / n * 360.0 - 180.0
    }

    fun tileYToLat(tileY: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom)
        val latRad = atan(sinh(PI * (1.0 - 2.0 * tileY / n)))
        return Math.toDegrees(latRad)
    }
}

/**
 * Interactive real-tile OpenStreetMap view showing the user's live GPS dot, live compass heading cone,
 * and tappable nearby mosque pins. Supports drag-to-pan, zoom +/-, and recentering with zero API keys.
 */
@Composable
fun LiveOsmMosqueMap(
    userLat: Double,
    userLon: Double,
    mosques: List<NearbyMosque>,
    selectedMosque: NearbyMosque?,
    compass: CompassState,
    defaultZoom: Int = 15,
    searchCenterLat: Double = userLat,
    searchCenterLon: Double = userLon,
    centerOnSelectedTrigger: Int = 0,
    onSearchThisArea: ((Double, Double) -> Unit)? = null,
    onSelectMosque: (NearbyMosque) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val tileSizeDp = 256.dp
    val tileSizePx = with(density) { tileSizeDp.toPx() }

    var zoom by remember { mutableIntStateOf(defaultZoom.coerceIn(12, 18)) }
    var centerLat by remember(searchCenterLat, searchCenterLon) { mutableDoubleStateOf(searchCenterLat) }
    var centerLon by remember(searchCenterLat, searchCenterLon) { mutableDoubleStateOf(searchCenterLon) }
    var hasUserDragged by remember(searchCenterLat, searchCenterLon) { mutableStateOf(false) }

    LaunchedEffect(defaultZoom) {
        zoom = defaultZoom.coerceIn(12, 18)
    }

    // Center smoothly on a mosque only when the user explicitly taps it
    LaunchedEffect(centerOnSelectedTrigger) {
        if (centerOnSelectedTrigger > 0) {
            selectedMosque?.let { m ->
                centerLat = m.latitude
                centerLon = m.longitude
                hasUserDragged = false
            }
        }
    }

    val pannedDistanceFromSearch = remember(centerLat, centerLon, searchCenterLat, searchCenterLon) {
        com.example.service.LocationHelper.calculateDistanceMeters(
            centerLat,
            centerLon,
            searchCenterLat,
            searchCenterLon
        )
    }
    val showSearchThisAreaButton = onSearchThisArea != null && hasUserDragged && pannedDistanceFromSearch >= 220.0

    val centerTileX = OsmMapProjection.lonToTileX(centerLon, zoom)
    val centerTileY = OsmMapProjection.latToTileY(centerLat, zoom)
    val baseTileX = floor(centerTileX).toInt()
    val baseTileY = floor(centerTileY).toInt()
    val maxTileIndex = (1 shl zoom) - 1

    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .background(Color(0xFFE5ECE6))
            .pointerInput(zoom) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    hasUserDragged = true
                    val currentTx = OsmMapProjection.lonToTileX(centerLon, zoom)
                    val currentTy = OsmMapProjection.latToTileY(centerLat, zoom)
                    val newTx = currentTx - (dragAmount.x / tileSizePx)
                    val newTy = (currentTy - (dragAmount.y / tileSizePx)).coerceIn(0.0, maxTileIndex.toDouble())
                    centerLon = OsmMapProjection.tileXToLon(newTx, zoom).coerceIn(-180.0, 180.0)
                    centerLat = OsmMapProjection.tileYToLat(newTy, zoom).coerceIn(-85.0, 85.0)
                }
            }
            .testTag("live_osm_map")
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        val halfW = viewportWidthPx / 2f
        val halfH = viewportHeightPx / 2f

        // 1. Render 3x3 OpenStreetMap raster tiles centered around current viewport
        for (dx in -1..1) {
            for (dy in -1..1) {
                val tx = baseTileX + dx
                val ty = baseTileY + dy
                if (ty < 0 || ty > maxTileIndex) continue
                val wrappedTx = ((tx % (maxTileIndex + 1)) + (maxTileIndex + 1)) % (maxTileIndex + 1)

                val offsetX = ((tx - centerTileX) * tileSizePx + halfW).roundToInt()
                val offsetY = ((ty - centerTileY) * tileSizePx + halfH).roundToInt()

                val tileUrl = "https://tile.openstreetmap.org/$zoom/$wrappedTx/$ty.png"
                val request = remember(tileUrl) {
                    ImageRequest.Builder(context)
                        .data(tileUrl)
                        .addHeader("User-Agent", "SadafIslamicAndroid/1.0 (Islamic Companion App)")
                        .crossfade(false)
                        .build()
                }

                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .offset { IntOffset(offsetX, offsetY) }
                        .size(tileSizeDp)
                )
            }
        }

        // Helper to project any lat/lon onto viewport pixel coordinates
        fun projectToScreen(lat: Double, lon: Double): Offset {
            val tx = OsmMapProjection.lonToTileX(lon, zoom)
            val ty = OsmMapProjection.latToTileY(lat, zoom)
            val x = ((tx - centerTileX) * tileSizePx + halfW).toFloat()
            val y = ((ty - centerTileY) * tileSizePx + halfH).toFloat()
            return Offset(x, y)
        }

        // 2. Draw User GPS Dot + Live Compass Heading Cone
        val userPos = projectToScreen(userLat, userLon)
        val isCompassLive = compass.hasCompassSensor && compass.isReceivingData
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (userPos.x in -60f..(size.width + 60f) && userPos.y in -60f..(size.height + 60f)) {
                if (isCompassLive) {
                    rotate(degrees = compass.azimuthDegrees, pivot = userPos) {
                        val coneLength = 42.dp.toPx()
                        val coneHalfWidth = 22.dp.toPx()
                        val conePath = Path().apply {
                            moveTo(userPos.x, userPos.y)
                            lineTo(userPos.x - coneHalfWidth, userPos.y - coneLength)
                            lineTo(userPos.x + coneHalfWidth, userPos.y - coneLength)
                            close()
                        }
                        drawPath(
                            path = conePath,
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF0284C7).copy(alpha = 0.42f),
                                    Color(0xFF0284C7).copy(alpha = 0.0f)
                                ),
                                center = userPos,
                                radius = coneLength
                            )
                        )
                    }
                }
                // User accuracy halo + blue dot
                drawCircle(color = Color(0xFF38BDF8).copy(alpha = 0.28f), radius = 16.dp.toPx(), center = userPos)
                drawCircle(color = Color.White, radius = 8.dp.toPx(), center = userPos)
                drawCircle(color = Color(0xFF0284C7), radius = 5.5.dp.toPx(), center = userPos)
            }
        }

        // Subtle Center Crosshair when panned away from last search center
        if (showSearchThisAreaButton) {
            Icon(
                imageVector = Icons.Filled.GpsNotFixed,
                contentDescription = null,
                tint = IslamicGreenPrimary.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(24.dp)
            )
        }

        // 3. Draw Tappable Mosque Pins
        val pinSizeDp = 34.dp
        val pinHalfPx = with(density) { (pinSizeDp / 2).toPx() }
        mosques.forEach { mosque ->
            val pos = projectToScreen(mosque.latitude, mosque.longitude)
            if (pos.x in -40f..(viewportWidthPx + 40f) && pos.y in -40f..(viewportHeightPx + 40f)) {
                val isSelected = selectedMosque?.id == mosque.id
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (pos.x - pinHalfPx).roundToInt(),
                                (pos.y - pinHalfPx).roundToInt()
                            )
                        }
                        .size(pinSizeDp)
                        .shadow(if (isSelected) 6.dp else 2.dp, CircleShape)
                        .clip(CircleShape)
                        .background(if (isSelected) IslamicGoldPrimary else IslamicGreenPrimary)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.5.dp,
                            color = Color.White,
                            shape = CircleShape
                        )
                        .clickable { onSelectMosque(mosque) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mosque,
                        contentDescription = mosque.name,
                        tint = Color.White,
                        modifier = Modifier.size(if (isSelected) 19.dp else 16.dp)
                    )
                }
            }
        }

        // 4. Floating "Search This Area" pill when user pans the map
        if (showSearchThisAreaButton && onSearchThisArea != null) {
            Surface(
                color = IslamicGreenPrimary,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 6.dp,
                border = androidx.compose.foundation.BorderStroke(1.2.dp, IslamicGoldPrimary),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .clickable {
                        hasUserDragged = false
                        onSearchThisArea(centerLat, centerLon)
                    }
                    .testTag("map_search_this_area_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = Color(0xFFFDE68A),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ابحث عن المساجد في هذه المنطقة",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else if (selectedMosque != null) {
            // Selected Mosque Callout Banner at Top-Start
            Surface(
                color = IslamicGreenPrimary.copy(alpha = 0.92f),
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .widthIn(max = 220.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Mosque,
                        contentDescription = null,
                        tint = IslamicGoldPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = selectedMosque.name,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 5. Floating Map Controls (Zoom +, Zoom -, Recenter)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SmallMapControlButton(
                icon = Icons.Filled.Add,
                contentDescription = "تكبير الخريطة",
                onClick = { zoom = (zoom + 1).coerceAtMost(18) }
            )
            SmallMapControlButton(
                icon = Icons.Filled.Remove,
                contentDescription = "تصغير الخريطة",
                onClick = { zoom = (zoom - 1).coerceAtLeast(12) }
            )
            SmallMapControlButton(
                icon = Icons.Filled.MyLocation,
                contentDescription = "العودة لموقعي",
                tint = Color(0xFF0284C7),
                onClick = {
                    centerLat = userLat
                    centerLon = userLon
                    hasUserDragged = false
                }
            )
        }

        // 6. OpenStreetMap Attribution Badge
        Surface(
            color = Color.White.copy(alpha = 0.82f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Text(
                text = "© OpenStreetMap",
                fontSize = 9.sp,
                color = Color(0xFF374151),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SmallMapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = IslamicGreenPrimary,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 3.dp,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Live directional compass badge that points directly toward the selected mosque as you turn the phone.
 */
@Composable
fun LiveMosqueDirectionBadge(
    mosqueBearingDegrees: Float,
    compass: CompassState
) {
    val isLive = compass.hasCompassSensor && compass.isReceivingData
    val relativeAngle = if (isLive) {
        CompassMath.shortestAngleDelta(compass.azimuthDegrees, mosqueBearingDegrees)
    } else {
        mosqueBearingDegrees
    }
    val isAhead = isLive && abs(relativeAngle) <= 15f

    var continuousAngle by remember { mutableFloatStateOf(relativeAngle) }
    LaunchedEffect(relativeAngle) {
        val curNorm = CompassMath.normalizeDegrees(continuousAngle)
        val targetNorm = CompassMath.normalizeDegrees(relativeAngle)
        continuousAngle += CompassMath.shortestAngleDelta(curNorm, targetNorm)
    }

    val animatedAngle by animateFloatAsState(
        targetValue = continuousAngle,
        animationSpec = tween(durationMillis = 120),
        label = "mosque_pointer_rot"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isAhead) Color(0xFFDCFCE7) else IslamicGreenLight,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isAhead) Color(0xFF10B981) else IslamicGreenPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(22.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        rotate(degrees = animatedAngle, pivot = center) {
                            val arrow = Path().apply {
                                moveTo(center.x, 2f)
                                lineTo(center.x - 8f, size.height - 3f)
                                lineTo(center.x, size.height - 8f)
                                lineTo(center.x + 8f, size.height - 3f)
                                close()
                            }
                            drawPath(path = arrow, color = Color.White)
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = when {
                            !isLive -> "اتجاه المسجد الجغرافي: ${mosqueBearingDegrees.roundToInt()}°"
                            isAhead -> "المسجد أمامك مباشرة ↑"
                            relativeAngle > 0f -> "اتجه لليمين بمقدار ${abs(relativeAngle).roundToInt()}° ↻"
                            else -> "اتجه لليسار بمقدار ${abs(relativeAngle).roundToInt()}° ↺"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isAhead) Color(0xFF047857) else IslamicGreenPrimary
                    )
                    Text(
                        text = if (isLive) "مؤشر البوصلة المباشر يتبع حركة هاتفك" else "فعّل مستشعر الاتجاه للتوجيه الحي",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
