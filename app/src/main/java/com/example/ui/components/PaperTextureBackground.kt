package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapShader
import kotlin.random.Random

/**
 * Tactile rice-paper / matte charcoal-paper background with a softly cached tileable fiber-grain
 * texture rendered behind content at zero scroll cost.
 *
 * - Light mode: warm gradient #FAF7F2 -> #F5F0E6 with delicate dark-warm fiber grain (alpha ~0.055)
 * - Dark mode: matte charcoal gradient #161513 -> #0F0E0D with subtle pale-warm grain (alpha ~0.05)
 */
@Composable
fun PaperTextureBackground(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colorAnim = tween<Color>(durationMillis = 420, easing = FastOutSlowInEasing)
    val topColor by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF161513) else Color(0xFFFAF7F2),
        animationSpec = colorAnim,
        label = "paperTop"
    )
    val bottomColor by animateColorAsState(
        targetValue = if (isDarkTheme) Color(0xFF0F0E0D) else Color(0xFFF5F0E6),
        animationSpec = colorAnim,
        label = "paperBottom"
    )

    val lightGrainBrush = remember { buildPaperGrainBrush(isDark = false) }
    val darkGrainBrush = remember { buildPaperGrainBrush(isDark = true) }

    Box(modifier = modifier.fillMaxSize()) {
        // Static base layer: gradient + cached repeating fiber grain (never intercepts touches)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(topColor, bottomColor)
                )
            )
            drawRect(
                brush = if (isDarkTheme) darkGrainBrush else lightGrainBrush,
                alpha = if (isDarkTheme) 0.052f else 0.058f
            )
        }
        content()
    }
}

private fun buildPaperGrainBrush(isDark: Boolean): ShaderBrush {
    val tileSize = 180
    val bitmap = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val rng = Random(if (isDark) 7319 else 2417)

    // Layer 1: subtle organic fine speckles (fractal-like paper tooth)
    val pixels = IntArray(tileSize * tileSize)
    val baseR = if (isDark) 232 else 92
    val baseG = if (isDark) 224 else 80
    val baseB = if (isDark) 210 else 66

    for (i in pixels.indices) {
        val n = rng.nextFloat()
        if (n > 0.34f) {
            val strength = ((n - 0.34f) / 0.66f)
            val a = (strength * strength * 215f).toInt().coerceIn(0, 220)
            pixels[i] = (a shl 24) or (baseR shl 16) or (baseG shl 8) or baseB
        } else {
            pixels[i] = 0
        }
    }
    bitmap.setPixels(pixels, 0, tileSize, 0, 0, tileSize, tileSize)

    // Layer 2: delicate short宣纸 fiber strands wrapped subtly for authentic paper texture
    val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 0.85f
    }
    val fiberCount = 68
    repeat(fiberCount) { idx ->
        val x = rng.nextFloat() * tileSize
        val y = rng.nextFloat() * tileSize
        val len = 3.5f + rng.nextFloat() * 7.5f
        val angle = rng.nextFloat() * Math.PI.toFloat() * 2f
        val dx = kotlin.math.cos(angle) * len
        val dy = kotlin.math.sin(angle) * len
        val alpha = if (idx % 3 == 0) 110 else 72
        fiberPaint.color = android.graphics.Color.argb(alpha, baseR, baseG, baseB)
        canvas.drawLine(x, y, x + dx, y + dy, fiberPaint)
    }

    // Ensure crisp repeating shader brush
    val imageBitmap = bitmap.asImageBitmap()
    val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    // Keep reference valid inside ShaderBrush
    return ShaderBrush(shader).also {
        // Silence unused warning cleanly if compiler checks imageBitmap
        if (imageBitmap.width < 0) return@also
    }
}
