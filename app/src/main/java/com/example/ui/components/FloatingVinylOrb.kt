package com.example.ui.components

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.LoraFontFamily
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

enum class VinylOrbTheme {
    PAPER,
    NIGHT
}

private enum class OrbDockSide {
    NONE,
    LEFT,
    RIGHT
}

private val FallbackLabelColors = listOf(
    Color(0xFF5D4B3C) to Color(0xFF3E3026),
    Color(0xFF3B5249) to Color(0xFF263630),
    Color(0xFF425060) to Color(0xFF2B3540),
    Color(0xFF5C4048) to Color(0xFF3E292F),
    Color(0xFF4C543B) to Color(0xFF333827)
)

/**
 * Low-distraction floating mini vinyl turntable orb for audio-reading playback.
 * Supports inertia-based rotation synced to playback rate, reduced-motion / low-power fallback,
 * progress ring around the outer rim, drag repositioning, and half-hidden left/right edge docking.
 */
@Composable
fun FloatingVinylOrb(
    isPlaying: Boolean,
    progress: Float,
    playbackRate: Float,
    theme: VinylOrbTheme,
    coverUrl: String? = null,
    onTogglePlay: () -> Unit,
    onDockChange: ((isDocked: Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
    bookTitle: String = "",
    onLongPressOpenReader: (() -> Unit)? = null,
    orbSize: Dp = 64.dp,
    anchorHorizontalMargin: Dp = 18.dp,
    anchorBottomPadding: Dp = 20.dp,
    anchorTopPadding: Dp = 16.dp,
    testTag: String = "floating_vinyl_orb"
) {
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentOnTogglePlay by rememberUpdatedState(onTogglePlay)
    val currentOnDockChange by rememberUpdatedState(onDockChange)
    val currentOnLongPress by rememberUpdatedState(onLongPressOpenReader)

    val orbCd = if (isPlaying) {
        stringResource(R.string.cd_vinyl_orb_playing)
    } else {
        stringResource(R.string.cd_vinyl_orb_paused)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(8f)
            .clipToBounds()
    ) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val orbSizePx = with(density) { orbSize.toPx() }
        val marginPx = with(density) { anchorHorizontalMargin.toPx() }
        val topPadPx = with(density) { anchorTopPadding.toPx() }
        val bottomPadPx = with(density) { anchorBottomPadding.toPx() }

        val leftRestX = marginPx.coerceAtMost((maxWidthPx - orbSizePx).coerceAtLeast(0f))
        val rightRestX = (maxWidthPx - orbSizePx - marginPx).coerceAtLeast(0f)
        val leftDockX = -orbSizePx * 0.5f
        val rightDockX = maxWidthPx - orbSizePx * 0.5f
        val minY = topPadPx.coerceAtMost((maxHeightPx - orbSizePx).coerceAtLeast(0f))
        val maxY = (maxHeightPx - orbSizePx - bottomPadPx).coerceAtLeast(minY)

        var initialized by remember { mutableStateOf(false) }
        var dockedSide by remember { mutableStateOf(OrbDockSide.NONE) }
        var restSide by remember { mutableStateOf(OrbDockSide.RIGHT) }
        var isPressed by remember { mutableStateOf(false) }
        var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
        var lastTapTimeMs by remember { mutableLongStateOf(0L) }

        val offsetX = remember { Animatable(rightRestX) }
        val offsetY = remember { Animatable(maxY) }

        val isDocked = dockedSide != OrbDockSide.NONE
        val currentIsDocked by rememberUpdatedState(isDocked)
        val currentDockedSide by rememberUpdatedState(dockedSide)
        val currentRestSide by rememberUpdatedState(restSide)

        LaunchedEffect(maxWidthPx, maxHeightPx, orbSizePx, marginPx, topPadPx, bottomPadPx) {
            if (!initialized) {
                offsetX.snapTo(rightRestX)
                offsetY.snapTo(maxY)
                initialized = true
            } else {
                val targetX = when (dockedSide) {
                    OrbDockSide.LEFT -> leftDockX
                    OrbDockSide.RIGHT -> rightDockX
                    OrbDockSide.NONE -> if (restSide == OrbDockSide.LEFT) leftRestX else rightRestX
                }
                offsetX.snapTo(targetX)
                offsetY.snapTo(offsetY.value.coerceIn(minY, maxY))
            }
        }

        val springSpec = remember {
            spring<Float>(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            )
        }

        fun animateToDock(side: OrbDockSide) {
            if (side == OrbDockSide.NONE) return
            val wasDocked = dockedSide != OrbDockSide.NONE
            dockedSide = side
            restSide = side
            val targetX = if (side == OrbDockSide.LEFT) leftDockX else rightDockX
            scope.launch {
                offsetX.animateTo(targetX, springSpec)
            }
            if (!wasDocked) {
                currentOnDockChange?.invoke(true)
            }
        }

        fun animateUndock(side: OrbDockSide) {
            val resolvedSide = if (side == OrbDockSide.LEFT) OrbDockSide.LEFT else OrbDockSide.RIGHT
            val wasDocked = dockedSide != OrbDockSide.NONE
            dockedSide = OrbDockSide.NONE
            restSide = resolvedSide
            val targetX = if (resolvedSide == OrbDockSide.LEFT) leftRestX else rightRestX
            scope.launch {
                offsetX.animateTo(targetX, springSpec)
            }
            if (wasDocked) {
                currentOnDockChange?.invoke(false)
            }
        }

        val pressScale by animateFloatAsState(
            targetValue = if (isPressed) 0.92f else 1.0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "vinylOrbPressScale"
        )
        val dockedAlpha by animateFloatAsState(
            targetValue = if (isDocked && !isPressed) 0.86f else 1.0f,
            animationSpec = tween(durationMillis = 240),
            label = "vinylOrbDockAlpha"
        )

        val currentLeftRestX by rememberUpdatedState(leftRestX)
        val currentRightRestX by rememberUpdatedState(rightRestX)
        val currentLeftDockX by rememberUpdatedState(leftDockX)
        val currentRightDockX by rememberUpdatedState(rightDockX)
        val currentMinY by rememberUpdatedState(minY)
        val currentMaxY by rememberUpdatedState(maxY)
        val currentMaxWidthPx by rememberUpdatedState(maxWidthPx)

        // Pure layout container with no pointerInput so all touches outside the orb
        // pass directly through to bookshelf cards, hero switcher, and reader pages.
        Box(modifier = Modifier.fillMaxSize()) {
            VinylOrbDisc(
                isPlaying = isPlaying,
                progress = progress.coerceIn(0f, 1f),
                playbackRate = playbackRate,
                theme = theme,
                coverUrl = coverUrl,
                bookTitle = bookTitle,
                orbSize = orbSize,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = offsetX.value.roundToInt(),
                            y = offsetY.value.roundToInt()
                        )
                    }
                    .size(orbSize)
                    .pointerInput(orbSizePx) {
                        val touchSlop = viewConfig.touchSlop
                        val doubleTapTimeoutMs = viewConfig.doubleTapTimeoutMillis
                        val longPressTimeoutMs = viewConfig.longPressTimeoutMillis
                        val dockEdgeTriggerPx = with(density) { 10.dp.toPx() }
                        val dockFlingVelocityPx = with(density) { 680.dp.toPx() }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                            down.consume()
                            isPressed = true

                            val startOrbX = offsetX.value
                            val startOrbY = offsetY.value
                            val startWorldPos = Offset(
                                x = startOrbX + down.position.x,
                                y = startOrbY + down.position.y
                            )
                            val velocityTracker = VelocityTracker()
                            velocityTracker.addPosition(down.uptimeMillis, startWorldPos)

                            var isDragging = false
                            var longPressTriggered = false

                            val longPressJob = if (!currentIsDocked && currentOnLongPress != null) {
                                scope.launch {
                                    delay(longPressTimeoutMs)
                                    if (!isDragging) {
                                        longPressTriggered = true
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = null
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnLongPress?.invoke()
                                    }
                                }
                            } else null

                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    val worldPos = Offset(
                                        x = offsetX.value + change.position.x,
                                        y = offsetY.value + change.position.y
                                    )
                                    velocityTracker.addPosition(change.uptimeMillis, worldPos)
                                    val dx = worldPos.x - startWorldPos.x
                                    val dy = worldPos.y - startWorldPos.y

                                    if (!isDragging && (dx * dx + dy * dy) > touchSlop * touchSlop) {
                                        isDragging = true
                                        longPressJob?.cancel()
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = null
                                        lastTapTimeMs = 0L
                                    }

                                    if (isDragging) {
                                        change.consume()
                                        val clampedX = (startOrbX + dx).coerceIn(
                                            currentLeftDockX,
                                            currentRightDockX
                                        )
                                        val clampedY = (startOrbY + dy).coerceIn(
                                            currentMinY,
                                            currentMaxY
                                        )
                                        scope.launch {
                                            offsetX.snapTo(clampedX)
                                            offsetY.snapTo(clampedY)
                                        }
                                    }
                                }
                            } finally {
                                longPressJob?.cancel()
                                isPressed = false
                            }

                            if (longPressTriggered) {
                                lastTapTimeMs = 0L
                                return@awaitEachGesture
                            }

                            if (isDragging) {
                                val vx = velocityTracker.calculateVelocity().x
                                val curX = offsetX.value
                                val centerX = curX + orbSizePx * 0.5f
                                val isLeftHalf = centerX < currentMaxWidthPx * 0.5f

                                val shouldDockLeft =
                                    curX <= currentLeftRestX - dockEdgeTriggerPx ||
                                        (isLeftHalf && vx < -dockFlingVelocityPx)
                                val shouldDockRight =
                                    curX >= currentRightRestX + dockEdgeTriggerPx ||
                                        (!isLeftHalf && vx > dockFlingVelocityPx)

                                when {
                                    shouldDockLeft -> animateToDock(OrbDockSide.LEFT)
                                    shouldDockRight -> animateToDock(OrbDockSide.RIGHT)
                                    isLeftHalf -> animateUndock(OrbDockSide.LEFT)
                                    else -> animateUndock(OrbDockSide.RIGHT)
                                }
                            } else {
                                // Tap handling
                                if (currentIsDocked) {
                                    lastTapTimeMs = 0L
                                    animateUndock(currentDockedSide)
                                } else {
                                    val nowMs = System.currentTimeMillis()
                                    val isDoubleTap = pendingSingleTapJob?.isActive == true &&
                                        (nowMs - lastTapTimeMs) in 1L..doubleTapTimeoutMs
                                    if (isDoubleTap) {
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = null
                                        lastTapTimeMs = 0L
                                        val targetSide = if (offsetX.value + orbSizePx * 0.5f < currentMaxWidthPx * 0.5f) {
                                            OrbDockSide.LEFT
                                        } else {
                                            OrbDockSide.RIGHT
                                        }
                                        animateToDock(targetSide)
                                    } else {
                                        lastTapTimeMs = nowMs
                                        pendingSingleTapJob?.cancel()
                                        pendingSingleTapJob = scope.launch {
                                            delay(220L)
                                            lastTapTimeMs = 0L
                                            currentOnTogglePlay()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .scale(pressScale)
                    .alpha(dockedAlpha)
                    .semantics {
                        contentDescription = orbCd
                        role = Role.Button
                        onClick {
                            if (isDocked) {
                                animateUndock(dockedSide)
                            } else {
                                currentOnTogglePlay()
                            }
                            true
                        }
                    }
                    .testTag(testTag)
            )
        }
    }
}

@Composable
private fun VinylOrbDisc(
    isPlaying: Boolean,
    progress: Float,
    playbackRate: Float,
    theme: VinylOrbTheme,
    coverUrl: String?,
    bookTitle: String,
    orbSize: Dp,
    modifier: Modifier = Modifier
) {
    val isNight = theme == VinylOrbTheme.NIGHT
    val reducedMotion = rememberReducedMotionEnabled()

    val discSize = orbSize - 8.dp
    val labelSize = discSize * 0.44f
    val ringStroke = 2.25.dp

    // Smooth theme palette transitions
    val backdropColor by animateColorAsState(
        targetValue = if (isNight) Color(0xD11A1A1D) else Color(0xDBFAF6EE),
        animationSpec = tween(260),
        label = "orbBackdrop"
    )
    val trackColor by animateColorAsState(
        targetValue = if (isNight) Color(0x1CFFFFFF) else Color(0x2E5C493A),
        animationSpec = tween(260),
        label = "orbTrack"
    )
    val progressColor by animateColorAsState(
        targetValue = if (isNight) Color(0xFF9FB0C1) else Color(0xFF946437),
        animationSpec = tween(260),
        label = "orbProgress"
    )
    val rimStrokeColor by animateColorAsState(
        targetValue = if (isNight) Color(0x1CFFFFFF) else Color(0x47C8B093),
        animationSpec = tween(260),
        label = "orbRim"
    )
    val pauseIconColor by animateColorAsState(
        targetValue = if (isNight) Color(0xE8ECE8E0) else Color(0xFFFBF5EB),
        animationSpec = tween(220),
        label = "orbPauseIcon"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) spring(stiffness = Spring.StiffnessHigh) else tween(280),
        label = "orbProgressSweep"
    )
    val pausedOverlayAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 0f else 1f,
        animationSpec = tween(220),
        label = "orbPausedOverlay"
    )

    // Inertia angular physics driven by Compose frame clock (requestAnimationFrame equivalent)
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentRate by rememberUpdatedState(playbackRate.coerceIn(0.5f, 2.5f))
    var rotationAngleDeg by remember { mutableFloatStateOf(0f) }
    var angularVelocityDegPerSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, reducedMotion) {
        if (reducedMotion) {
            angularVelocityDegPerSec = 0f
            return@LaunchedEffect
        }
        if (!isPlaying && abs(angularVelocityDegPerSec) < 0.15f) {
            angularVelocityDegPerSec = 0f
            return@LaunchedEffect
        }

        var lastFrameNanos = 0L
        while (true) {
            val shouldContinue = withFrameNanos { frameNanos ->
                val dt = if (lastFrameNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastFrameNanos = frameNanos

                val targetVel = if (currentIsPlaying) 36f * currentRate else 0f
                // Faster torque pickup on start, longer authentic vinyl brake coast-down on pause
                val dampingRate = if (currentIsPlaying && angularVelocityDegPerSec < targetVel) {
                    3.2f
                } else {
                    1.9f
                }
                val blend = 1f - exp(-dampingRate * dt)
                angularVelocityDegPerSec += (targetVel - angularVelocityDegPerSec) * blend

                if (!currentIsPlaying && abs(angularVelocityDegPerSec) < 0.15f) {
                    angularVelocityDegPerSec = 0f
                    false
                } else {
                    rotationAngleDeg = (rotationAngleDeg + angularVelocityDegPerSec * dt) % 360f
                    true
                }
            }
            if (!shouldContinue) break
        }
    }

    val hasLocalFile = !coverUrl.isNullOrBlank() &&
        !coverUrl.startsWith("http") &&
        !coverUrl.startsWith("content://") &&
        File(coverUrl).exists()
    val hasRemoteOrUri = !coverUrl.isNullOrBlank() &&
        (coverUrl.startsWith("http") || coverUrl.startsWith("content://"))
    val coverModel: Any? = when {
        hasLocalFile -> File(coverUrl)
        hasRemoteOrUri -> coverUrl
        else -> null
    }
    val labelPalette = remember(bookTitle) {
        FallbackLabelColors[abs(bookTitle.hashCode()) % FallbackLabelColors.size]
    }
    val monogram = remember(bookTitle) {
        bookTitle.trim().firstOrNull()?.toString().orEmpty()
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Stationary outer ambient shadow + subtle frosted ring halo + progress arc
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokePx = ringStroke.toPx()

            // Soft theme-aware ambient drop shadow (no harsh glare in night mode)
            val shadowColor = if (isNight) Color(0x66000000) else Color(0x363B2B1E)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(shadowColor, Color.Transparent),
                    center = Offset(center.x, center.y + 3.dp.toPx()),
                    radius = radius
                ),
                radius = radius,
                center = Offset(center.x, center.y + 3.dp.toPx())
            )

            // Translucent ring backing keeps progress crisp over busy pages
            val ringRadius = radius - strokePx * 0.65f
            drawCircle(
                color = backdropColor,
                radius = ringRadius + strokePx * 0.45f,
                center = center
            )

            // Progress ring track & active arc
            val arcDiameter = ringRadius * 2f
            val arcTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = Size(arcDiameter, arcDiameter),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0.002f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        // Rotating vinyl body + grooves + center cover label
        Box(
            modifier = Modifier
                .size(discSize)
                .graphicsLayer { rotationZ = rotationAngleDeg }
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)

                val baseColors = if (isNight) {
                    listOf(Color(0xFF2D2F34), Color(0xFF1C1D21), Color(0xFF121316))
                } else {
                    listOf(Color(0xFF4A3A30), Color(0xFF2E221B), Color(0xFF1E1612))
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = baseColors,
                        center = Offset(c.x - r * 0.14f, c.y - r * 0.14f),
                        radius = r * 1.15f
                    ),
                    radius = r,
                    center = c
                )

                // Subtle concentric record grooves
                val grooveColor = if (isNight) Color(0xFFBAB6AE) else Color(0xFFD8C2A2)
                val grooveRadii = floatArrayOf(0.56f, 0.64f, 0.71f, 0.78f, 0.85f, 0.91f)
                grooveRadii.forEachIndexed { idx, frac ->
                    val baseAlpha = if (isNight) 0.055f else 0.085f
                    val alpha = if (idx % 2 == 0) baseAlpha else baseAlpha * 0.68f
                    drawCircle(
                        color = grooveColor.copy(alpha = alpha),
                        radius = r * frac,
                        center = c,
                        style = Stroke(width = 0.65.dp.toPx())
                    )
                }

                // Crisp subtle vinyl edge bevel
                drawCircle(
                    color = rimStrokeColor,
                    radius = r - 0.5.dp.toPx(),
                    center = c,
                    style = Stroke(width = 0.75.dp.toPx())
                )
            }

            // Center label (book cover thumbnail or warm minimalist monogram)
            Box(
                modifier = Modifier
                    .size(labelSize)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(labelPalette.first, labelPalette.second)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (coverModel != null) {
                    AsyncImage(
                        model = coverModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (monogram.isNotEmpty()) {
                    Text(
                        text = monogram,
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = if (isNight) Color(0xFFE6E0D5) else Color(0xFFFBF3E6)
                    )
                }
            }

            // Thin inner label border
            Canvas(modifier = Modifier.size(labelSize)) {
                drawCircle(
                    color = if (isNight) Color(0x26FFFFFF) else Color(0x6EE8DAC6),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }
        }

        // Stationary diagonal anisotropic sheen + center spindle dot (never strobes while rotating)
        Canvas(modifier = Modifier.size(discSize)) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)

            val sheenPeak = if (isNight) Color(0x14EBE7DF) else Color(0x26FFF4E0)
            val labelR = labelSize.toPx() * 0.5f
            val outerR = r * 0.96f
            val bandWidth = (outerR - labelR).coerceAtLeast(1f)
            val midR = labelR + bandWidth * 0.5f
            drawCircle(
                brush = Brush.sweepGradient(
                    0.00f to Color.Transparent,
                    0.07f to sheenPeak,
                    0.16f to Color.Transparent,
                    0.50f to Color.Transparent,
                    0.57f to sheenPeak,
                    0.66f to Color.Transparent,
                    1.00f to Color.Transparent,
                    center = c
                ),
                radius = midR,
                center = c,
                style = Stroke(width = bandWidth)
            )

            // Spindle pin dot
            val pinOuterColor = if (isNight) Color(0xFF9EA2A8) else Color(0xFFE9D8BE)
            val pinInnerColor = if (isNight) Color(0xFF101114) else Color(0xFF1C1410)
            drawCircle(color = pinOuterColor, radius = 2.6.dp.toPx(), center = c)
            drawCircle(color = pinInnerColor, radius = 1.2.dp.toPx(), center = c)
        }

        // Pause overlay: restrained translucent scrim + crisp play glyph only when paused
        if (pausedOverlayAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .size(labelSize + 2.dp)
                    .graphicsLayer { alpha = pausedOverlayAlpha }
                    .clip(CircleShape)
                    .background(
                        if (isNight) Color(0x880E0F12) else Color(0x70261B15)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = pauseIconColor,
                    modifier = Modifier
                        .size(14.dp)
                        .offset(x = 0.8.dp)
                )
            }
        }
    }
}

@Composable
private fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reduced by remember { mutableStateOf(checkReducedMotion(context)) }

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduced = checkReducedMotion(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return reduced
}

private fun checkReducedMotion(context: Context): Boolean {
    val animatorScale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)
    val powerSave = runCatching {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }.getOrDefault(false)
    return animatorScale == 0f || powerSave
}
