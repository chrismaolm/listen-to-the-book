package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Transparent, edge-feathered 60fps Canvas idle micro-landscape stage placed above the bottom
 * navigation bar on the bookshelf screen. Randomly cycles among 6 serene reading/listening scenes
 * with 600ms cross-fades and smoothly adapts its palette between Light and Dark themes.
 */
@Composable
fun BookshelfIdleStage(
    isDarkTheme: Boolean,
    isPlayingAudio: Boolean,
    modifier: Modifier = Modifier
) {
    // Smooth theme color interpolation (zero white/black flashes on theme switch)
    val themeAnimSpec = tween<Color>(durationMillis = 550, easing = FastOutSlowInEasing)
    val horizonColor by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF343A46) else Color(0xFFD7DCE2),
        animationSpec = themeAnimSpec,
        label = "idleHorizon"
    )
    val inkPrimary by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFEAE4D7) else Color(0xFF606A78),
        animationSpec = themeAnimSpec,
        label = "idleInkPrimary"
    )
    val inkSecondary by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFA8A295) else Color(0xFF8A94A3),
        animationSpec = themeAnimSpec,
        label = "idleInkSecondary"
    )
    val inkFaint by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF5F626E) else Color(0xFFB5BDC9),
        animationSpec = themeAnimSpec,
        label = "idleInkFaint"
    )
    val paperFill by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF20232A) else Color(0xFFF7F8FA),
        animationSpec = themeAnimSpec,
        label = "idlePaperFill"
    )
    val accentWarm by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFF2C26B) else Color(0xFFE0A370),
        animationSpec = themeAnimSpec,
        label = "idleAccentWarm"
    )
    val accentCool by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFA9C3B8) else Color(0xFF8EB0A0),
        animationSpec = themeAnimSpec,
        label = "idleAccentCool"
    )
    val scarfAccent by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFFDF9F7A) else Color(0xFFC98C78),
        animationSpec = themeAnimSpec,
        label = "idleScarfAccent"
    )
    val darkFactor by animateFloatAsState(
        targetValue = if (isDarkTheme) 1f else 0f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "idleDarkFactor"
    )

    val palette = IdleStagePalette(
        horizon = horizonColor,
        inkPrimary = inkPrimary,
        inkSecondary = inkSecondary,
        inkFaint = inkFaint,
        paperFill = paperFill,
        accentWarm = accentWarm,
        accentCool = accentCool,
        scarfAccent = scarfAccent,
        darkFactor = darkFactor
    )

    fun pickInitialScene(playing: Boolean): IdleStageScene {
        val entries = IdleStageScene.entries
        return if (playing && Random.nextFloat() < 0.6f) {
            IdleStageScene.SOUNDWAVE_BOOKMARKS
        } else {
            entries[Random.nextInt(entries.size)]
        }
    }

    fun pickNextScene(current: IdleStageScene, playing: Boolean): IdleStageScene {
        val candidates = IdleStageScene.entries.filter { it != current }
        return if (playing && current != IdleStageScene.SOUNDWAVE_BOOKMARKS && Random.nextFloat() < 0.45f) {
            IdleStageScene.SOUNDWAVE_BOOKMARKS
        } else {
            candidates[Random.nextInt(candidates.size)]
        }
    }

    var currentScene by remember { mutableStateOf(pickInitialScene(isPlayingAudio)) }
    var previousScene by remember { mutableStateOf<IdleStageScene?>(null) }
    var manualSwitchNonce by remember { mutableIntStateOf(0) }
    val crossFade = remember { Animatable(1f) }
    var wasPlayingAudio by remember { mutableStateOf(isPlayingAudio) }

    // Switch immediately when user taps stage, or gently prioritize soundwave when audio starts
    LaunchedEffect(isPlayingAudio) {
        if (isPlayingAudio && !wasPlayingAudio && currentScene != IdleStageScene.SOUNDWAVE_BOOKMARKS) {
            previousScene = currentScene
            currentScene = IdleStageScene.SOUNDWAVE_BOOKMARKS
            crossFade.snapTo(0f)
            crossFade.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
            previousScene = null
        }
        wasPlayingAudio = isPlayingAudio
    }

    // 600ms cross-fade on manual tap
    LaunchedEffect(manualSwitchNonce) {
        if (manualSwitchNonce > 0) {
            previousScene = currentScene
            currentScene = pickNextScene(currentScene, isPlayingAudio)
            crossFade.snapTo(0f)
            crossFade.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
            previousScene = null
        }
    }

    // Auto-rotate every 20..30 seconds with 600ms cross-fade
    LaunchedEffect(manualSwitchNonce, currentScene) {
        val waitMs = Random.nextLong(20_000L, 30_001L)
        delay(waitMs)
        previousScene = currentScene
        currentScene = pickNextScene(currentScene, isPlayingAudio)
        crossFade.snapTo(0f)
        crossFade.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
        previousScene = null
    }

    // Single lightweight 60fps frame clock
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
            .semantics { contentDescription = "阅读微景观动画，轻点切换场景" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = { manualSwitchNonce += 1 }
            )
            .testTag("bookshelf_idle_stage")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    // Feather left & right edges smoothly to transparent
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.10f to Color.Black,
                            0.90f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                    // Gentle feather at top edge so rising particles/planes never clip abruptly
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.10f to Color.Black,
                            1.0f to Color.Black
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            val fadeProgress = crossFade.value
            val prev = previousScene
            if (prev != null && fadeProgress < 1f) {
                val outAlpha = (1f - fadeProgress).coerceIn(0f, 1f)
                renderScene(prev, elapsedSec, isPlayingAudio, palette, outAlpha)
            }
            renderScene(currentScene, elapsedSec, isPlayingAudio, palette, fadeProgress.coerceIn(0f, 1f))
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.renderScene(
    scene: IdleStageScene,
    t: Float,
    isPlayingAudio: Boolean,
    palette: IdleStagePalette,
    alpha: Float
) {
    if (alpha <= 0.005f) return
    when (scene) {
        IdleStageScene.HEADPHONE_WALK -> drawHeadphoneWalkScene(t, palette, alpha)
        IdleStageScene.BOOK_PAPER_PLANE -> drawBookPaperPlaneScene(t, palette, alpha)
        IdleStageScene.SLEEPING_CAT_LAMP -> drawSleepingCatLampScene(t, palette, alpha)
        IdleStageScene.SKATING_BOOKWORMS -> drawSkatingBookwormsScene(t, palette, alpha)
        IdleStageScene.TEA_READING_TIME -> drawTeaReadingTimeScene(t, palette, alpha)
        IdleStageScene.SOUNDWAVE_BOOKMARKS -> drawSoundwaveBookmarksScene(t, isPlayingAudio, palette, alpha)
    }
}
