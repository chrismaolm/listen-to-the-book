package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.AppIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.TtsPlaybackState
import com.example.ui.theme.LoraFontFamily
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val CoverPalettes = listOf(
    Color(0xFF1E3A34) to Color(0xFF2D594D),
    Color(0xFF3E2D24) to Color(0xFF6B4C3B),
    Color(0xFF243447) to Color(0xFF3B5673),
    Color(0xFF4A2B36) to Color(0xFF734254),
    Color(0xFF334028) to Color(0xFF526640)
)

@Composable
fun BookCoverArt(
    title: String,
    author: String,
    format: String,
    localCoverPath: String?,
    modifier: Modifier = Modifier,
    showFormatBadge: Boolean = true
) {
    val coverShape = RoundedCornerShape(10.dp)
    val hasCoverFile = !localCoverPath.isNullOrBlank() && File(localCoverPath).exists()
    Box(
        modifier = modifier
            .clip(coverShape)
            .background(MaterialTheme.colorScheme.surfaceVariant, coverShape)
    ) {
        if (hasCoverFile) {
            AsyncImage(
                model = File(localCoverPath),
                contentDescription = stringResource(R.string.cd_book_cover),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(coverShape)
            )
            if (showFormatBadge && format.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = format,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        } else {
            val palette = CoverPalettes[abs(title.hashCode()) % CoverPalettes.size]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(palette.first, palette.second)
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = 0.22f))
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    if (showFormatBadge && format.isNotBlank()) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = format,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF7E4C6),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.height(1.dp))
                    }
                    Column {
                        Text(
                            text = title,
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            color = Color(0xFFFDF8EE),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (author.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = author,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFDCD3C2),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 18.dp
) {
    val transition = rememberInfiniteTransition(label = "eqTransition")
    val bar1 by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(560, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(370, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq3"
    )
    val bar4 by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(490, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eq4"
    )

    val ratios = if (isPlaying) listOf(bar1, bar2, bar3, bar4) else listOf(0.35f, 0.55f, 0.42f, 0.30f)

    Row(
        modifier = modifier.height(maxHeight),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        ratios.forEach { ratio ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(maxHeight * ratio)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
fun MiniAudioPlayerBar(
    ttsState: TtsPlaybackState,
    onOpenReader: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextChapter: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bookId = ttsState.activeBookId ?: return
    val playScale by animateFloatAsState(
        targetValue = if (ttsState.isPlaying) 1.08f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "miniPlayScale"
    )
    val percent = (ttsState.progressPercent * 100).roundToInt().coerceIn(0, 100)

    val playerShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .bouncyClickable(
                shape = playerShape,
                backgroundColor = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                pressedScale = 0.99f,
                onClick = { onOpenReader(bookId) }
            )
            .testTag("mini_audio_player")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { ttsState.progressPercent.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedEqualizerBars(
                        isPlaying = ttsState.isPlaying,
                        barColor = MaterialTheme.colorScheme.primary,
                        maxHeight = 16.dp
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ttsState.activeBookTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ttsState.currentChapterTitle} · $percent% · ${String.format("%.2gx", ttsState.speechRate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .scale(playScale)
                        .bouncyClickable(
                            shape = CircleShape,
                            backgroundColor = MaterialTheme.colorScheme.primary,
                            shadowElevation = 3.dp,
                            pressedScale = 0.94f,
                            onClick = onTogglePlayPause
                        )
                        .testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (ttsState.isPlaying) AppIcons.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onNextChapter,
                    modifier = Modifier.testTag("mini_player_next_chapter")
                ) {
                    Icon(
                        imageVector = AppIcons.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_chapter),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("mini_player_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "关闭播放器",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
