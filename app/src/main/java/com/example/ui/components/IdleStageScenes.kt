package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal data class IdleStagePalette(
    val horizon: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkFaint: Color,
    val paperFill: Color,
    val accentWarm: Color,
    val accentCool: Color,
    val scarfAccent: Color,
    val darkFactor: Float
)

internal enum class IdleStageScene {
    HEADPHONE_WALK,
    BOOK_PAPER_PLANE,
    SLEEPING_CAT_LAMP,
    SKATING_BOOKWORMS,
    TEA_READING_TIME,
    SOUNDWAVE_BOOKMARKS
}

private fun DrawScope.drawHorizonLine(
    y: Float,
    color: Color,
    alpha: Float,
    strokeWidth: Float = 1.2.dp.toPx()
) {
    drawLine(
        color = color.copy(alpha = alpha * 0.9f),
        start = Offset(size.width * 0.04f, y),
        end = Offset(size.width * 0.96f, y),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawAmbientHalo(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float
) {
    if (alpha <= 0.005f || radius <= 1f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawBookStack(
    baseRightX: Float,
    groundY: Float,
    u: Float,
    palette: IdleStagePalette,
    alpha: Float
) {
    val books = listOf(
        Triple(44f, 8.5f, 0f),
        Triple(38f, 7.5f, 3f),
        Triple(31f, 6.5f, -2f)
    )
    var currentY = groundY
    books.forEachIndexed { idx, (bw, bh, shift) ->
        val w = bw * u
        val h = bh * u
        val left = baseRightX - w + shift * u
        val top = currentY - h
        val strokeColor = if (idx == 1) palette.accentCool.copy(alpha = alpha * 0.85f)
        else palette.inkSecondary.copy(alpha = alpha * 0.9f)
        drawRoundRect(
            color = palette.paperFill.copy(alpha = alpha * 0.92f),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(2.2f * u, 2.2f * u)
        )
        drawRoundRect(
            color = strokeColor,
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(2.2f * u, 2.2f * u),
            style = Stroke(width = 1.2f * u)
        )
        // Spine band & tiny page lines
        drawLine(
            color = palette.inkFaint.copy(alpha = alpha * 0.75f),
            start = Offset(left + w * 0.22f, top + h * 0.5f),
            end = Offset(left + w * 0.82f, top + h * 0.5f),
            strokeWidth = 0.8f * u,
            cap = StrokeCap.Round
        )
        if (idx == 0) {
            // Tiny bookmark ribbon peeking out
            val rx = left + w * 0.76f
            val ribbon = Path().apply {
                moveTo(rx, top + h * 0.25f)
                lineTo(rx + 4.5f * u, top + h * 0.25f)
                lineTo(rx + 4.5f * u, top + h + 4.2f * u)
                lineTo(rx + 2.25f * u, top + h + 2.1f * u)
                lineTo(rx, top + h + 4.2f * u)
                close()
            }
            drawPath(ribbon, color = palette.scarfAccent.copy(alpha = alpha * 0.85f))
        }
        currentY = top
    }
}

/** Scene A: Headphone walker with gently drifting music notes & soft sound arcs. */
internal fun DrawScope.drawHeadphoneWalkScene(
    t: Float,
    palette: IdleStagePalette,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    val u = (h / 120f).coerceIn(0.65f, 1.5f)
    val groundY = h * 0.79f

    // Subtle ambient bokeh circles
    val bokehAlpha = (0.09f + 0.08f * palette.darkFactor) * alpha
    drawAmbientHalo(Offset(w * 0.25f, h * 0.36f), 32f * u, palette.accentWarm, bokehAlpha)
    drawAmbientHalo(Offset(w * 0.74f, h * 0.42f), 28f * u, palette.accentCool, bokehAlpha)

    drawHorizonLine(groundY, palette.horizon, alpha)

    // Drifting ground pebbles
    for (i in 0..4) {
        val drift = ((i * 0.23f - t * 0.018f) % 1f + 1f) % 1f
        val px = w * (0.08f + drift * 0.84f)
        val py = groundY + (3.5f + (i % 2) * 3f) * u
        drawLine(
            color = palette.inkFaint.copy(alpha = alpha * 0.55f),
            start = Offset(px - (4f + i) * u, py),
            end = Offset(px + (4f + i) * u, py),
            strokeWidth = 1.0f * u,
            cap = StrokeCap.Round
        )
    }

    // Slow calm stroll across middle band
    val patrolPhase = (t * 0.17f) % (2f * PI.toFloat())
    val dir = if (cos(patrolPhase) >= 0f) 1f else -1f
    val walkerX = w * (0.5f + 0.24f * sin(patrolPhase))
    val gait = t * 4.4f
    val bob = abs(sin(gait)) * 2.2f * u
    val hipY = groundY - 13f * u - bob
    val shoulderY = hipY - 14f * u
    val headCenter = Offset(walkerX, shoulderY - 9.5f * u)

    // Soft ground shadow oval
    drawOval(
        color = palette.inkFaint.copy(alpha = alpha * (0.28f - 0.1f * palette.darkFactor)),
        topLeft = Offset(walkerX - 11f * u, groundY - 2f * u),
        size = Size(22f * u, 4f * u)
    )

    // Legs
    val legSwing = sin(gait) * 6.5f * u
    drawLine(
        color = palette.inkPrimary.copy(alpha = alpha * 0.82f),
        start = Offset(walkerX, hipY),
        end = Offset(walkerX - legSwing, groundY - 0.6f * u),
        strokeWidth = 2.4f * u,
        cap = StrokeCap.Round
    )
    drawLine(
        color = palette.inkPrimary.copy(alpha = alpha),
        start = Offset(walkerX, hipY),
        end = Offset(walkerX + legSwing, groundY - 0.6f * u),
        strokeWidth = 2.4f * u,
        cap = StrokeCap.Round
    )

    // Torso (minimal coat silhouette)
    val coatPath = Path().apply {
        moveTo(walkerX - 5.5f * u, shoulderY + 1.5f * u)
        lineTo(walkerX + 5.5f * u, shoulderY + 1.5f * u)
        lineTo(walkerX + 7.5f * u, hipY + 1.5f * u)
        lineTo(walkerX - 7.5f * u, hipY + 1.5f * u)
        close()
    }
    drawPath(coatPath, color = palette.inkPrimary.copy(alpha = alpha))

    // Scarf fluttering slightly behind
    val scarfWave = sin(t * 3.8f) * 2.5f * u
    val scarfPath = Path().apply {
        moveTo(walkerX - dir * 1f * u, shoulderY + 2f * u)
        quadraticTo(
            walkerX - dir * 9f * u,
            shoulderY + 3f * u + scarfWave,
            walkerX - dir * 14f * u,
            shoulderY + 7.5f * u - scarfWave * 0.5f
        )
    }
    drawPath(
        scarfPath,
        color = palette.scarfAccent.copy(alpha = alpha * 0.9f),
        style = Stroke(width = 2.6f * u, cap = StrokeCap.Round)
    )

    // Swinging arm
    val armSwing = -sin(gait) * 4.5f * u
    drawLine(
        color = palette.inkPrimary.copy(alpha = alpha * 0.85f),
        start = Offset(walkerX + dir * 2f * u, shoulderY + 3.5f * u),
        end = Offset(walkerX + dir * 2f * u + armSwing, hipY + 1f * u),
        strokeWidth = 2.0f * u,
        cap = StrokeCap.Round
    )

    // Head
    drawCircle(
        color = palette.inkPrimary.copy(alpha = alpha),
        radius = 7.2f * u,
        center = headCenter
    )

    // Headphones arc + ear cup + gentle LED indicator
    drawArc(
        color = palette.inkSecondary.copy(alpha = alpha),
        startAngle = 195f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(headCenter.x - 8.6f * u, headCenter.y - 9.0f * u),
        size = Size(17.2f * u, 16.5f * u),
        style = Stroke(width = 1.9f * u, cap = StrokeCap.Round)
    )
    val cupCenter = Offset(headCenter.x - dir * 2.2f * u, headCenter.y + 0.6f * u)
    drawOval(
        color = palette.accentCool.copy(alpha = alpha * 0.95f),
        topLeft = Offset(cupCenter.x - 3.2f * u, cupCenter.y - 4.1f * u),
        size = Size(6.4f * u, 8.2f * u)
    )
    val ledPulse = 0.55f + 0.45f * sin(t * 3.2f)
    drawAmbientHalo(
        cupCenter,
        (7f + 4f * palette.darkFactor) * u,
        palette.accentWarm,
        alpha * ledPulse * (0.28f + 0.42f * palette.darkFactor)
    )
    drawCircle(
        color = palette.accentWarm.copy(alpha = alpha * ledPulse),
        radius = 1.3f * u,
        center = Offset(cupCenter.x, cupCenter.y + 1.0f * u)
    )

    // Floating soundwave arcs near head
    for (k in 0..1) {
        val wp = ((t * 0.62f + k * 0.5f) % 1f)
        val wa = sin(wp * PI.toFloat()) * alpha * 0.55f
        val r = (12f + wp * 13f) * u
        drawArc(
            color = palette.inkSecondary.copy(alpha = wa),
            startAngle = if (dir > 0) -48f else 132f,
            sweepAngle = 68f,
            useCenter = false,
            topLeft = Offset(headCenter.x - r, headCenter.y - r - 4f * u),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = 1.2f * u, cap = StrokeCap.Round)
        )
    }

    // Floating music notes (2 staggered cycles)
    for (i in 0..1) {
        val cycle = ((t * 0.34f + i * 0.52f) % 1f)
        val noteAlpha = sin(cycle * PI.toFloat()).coerceIn(0f, 1f) * alpha * 0.85f
        val nx = walkerX + sin(cycle * 5.2f + i * 2.1f) * 14f * u + (if (i == 0) 10f else -8f) * u
        val ny = headCenter.y - 12f * u - cycle * 34f * u
        val noteColor = if (i == 0) palette.inkPrimary else palette.accentWarm
        drawMusicNote(Offset(nx, ny), u * (0.85f + cycle * 0.25f), noteColor.copy(alpha = noteAlpha), doubleNote = i == 1)
    }
}

private fun DrawScope.drawMusicNote(
    origin: Offset,
    scale: Float,
    color: Color,
    doubleNote: Boolean
) {
    val headR = 2.6f * scale
    drawOval(
        color = color,
        topLeft = Offset(origin.x - headR, origin.y - headR * 0.72f),
        size = Size(headR * 2.1f, headR * 1.45f)
    )
    drawLine(
        color = color,
        start = Offset(origin.x + headR * 0.9f, origin.y),
        end = Offset(origin.x + headR * 0.9f, origin.y - 10.5f * scale),
        strokeWidth = 1.3f * scale,
        cap = StrokeCap.Round
    )
    if (doubleNote) {
        val dx = 6.5f * scale
        val dy = -2f * scale
        drawOval(
            color = color,
            topLeft = Offset(origin.x + dx - headR, origin.y + dy - headR * 0.72f),
            size = Size(headR * 2.1f, headR * 1.45f)
        )
        drawLine(
            color = color,
            start = Offset(origin.x + dx + headR * 0.9f, origin.y + dy),
            end = Offset(origin.x + dx + headR * 0.9f, origin.y + dy - 10.5f * scale),
            strokeWidth = 1.3f * scale,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(origin.x + headR * 0.9f, origin.y - 10.5f * scale),
            end = Offset(origin.x + dx + headR * 0.9f, origin.y + dy - 10.5f * scale),
            strokeWidth = 1.9f * scale,
            cap = StrokeCap.Round
        )
    } else {
        val flag = Path().apply {
            moveTo(origin.x + headR * 0.9f, origin.y - 10.5f * scale)
            quadraticTo(
                origin.x + headR * 0.9f + 6f * scale,
                origin.y - 8.5f * scale,
                origin.x + headR * 0.9f + 4f * scale,
                origin.y - 4f * scale
            )
        }
        drawPath(flag, color = color, style = Stroke(width = 1.3f * scale, cap = StrokeCap.Round))
    }
}

/** Scene B: Open miniature book with turning page and soaring origami paper plane. */
internal fun DrawScope.drawBookPaperPlaneScene(
    t: Float,
    palette: IdleStagePalette,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    val u = (h / 120f).coerceIn(0.65f, 1.5f)
    val groundY = h * 0.79f
    val bookX = w * 0.34f
    val bookW = 46f * u

    drawAmbientHalo(Offset(bookX, groundY - 26f * u), 48f * u, palette.accentWarm, alpha * (0.09f + 0.14f * palette.darkFactor))
    drawAmbientHalo(Offset(w * 0.68f, h * 0.30f), 30f * u, palette.accentCool, alpha * (0.07f + 0.08f * palette.darkFactor))
    drawHorizonLine(groundY, palette.horizon, alpha)

    // Small background pebble stack/accent
    drawCircle(
        color = palette.accentCool.copy(alpha = alpha * 0.45f),
        radius = 2.2f * u,
        center = Offset(bookX - bookW - 14f * u, groundY - 2f * u)
    )

    // Open book cover base
    val coverPath = Path().apply {
        moveTo(bookX - bookW - 3f * u, groundY)
        lineTo(bookX - 2f * u, groundY + 1.5f * u)
        lineTo(bookX + 2f * u, groundY + 1.5f * u)
        lineTo(bookX + bookW + 3f * u, groundY)
    }
    drawPath(coverPath, color = palette.inkPrimary.copy(alpha = alpha), style = Stroke(width = 2.0f * u, cap = StrokeCap.Round))

    // Left & right resting page mounds
    val leftPage = Path().apply {
        moveTo(bookX, groundY - 1.5f * u)
        cubicTo(bookX - bookW * 0.35f, groundY - 15f * u, bookX - bookW * 0.8f, groundY - 11f * u, bookX - bookW, groundY - 5f * u)
        lineTo(bookX - bookW, groundY)
        lineTo(bookX, groundY)
        close()
    }
    val rightPage = Path().apply {
        moveTo(bookX, groundY - 1.5f * u)
        cubicTo(bookX + bookW * 0.35f, groundY - 15f * u, bookX + bookW * 0.8f, groundY - 11f * u, bookX + bookW, groundY - 5f * u)
        lineTo(bookX + bookW, groundY)
        lineTo(bookX, groundY)
        close()
    }
    drawPath(leftPage, color = palette.paperFill.copy(alpha = alpha * 0.92f))
    drawPath(rightPage, color = palette.paperFill.copy(alpha = alpha * 0.92f))
    drawPath(leftPage, color = palette.inkSecondary.copy(alpha = alpha * 0.9f), style = Stroke(width = 1.25f * u, join = StrokeJoin.Round))
    drawPath(rightPage, color = palette.inkSecondary.copy(alpha = alpha * 0.9f), style = Stroke(width = 1.25f * u, join = StrokeJoin.Round))

    // Soft flipping page every ~3.2s
    val flipCycle = (t % 3.2f) / 3.2f
    if (flipCycle < 0.56f) {
        val p = flipCycle / 0.56f
        val ease = 0.5f - 0.5f * cos(p * PI.toFloat())
        val tipX = bookX + bookW * 0.92f * cos(ease * PI.toFloat())
        val tipY = groundY - 8f * u - sin(ease * PI.toFloat()) * 27f * u
        val ctrlX = bookX + bookW * 0.48f * cos(ease * PI.toFloat())
        val ctrlY = groundY - 17f * u - sin(ease * PI.toFloat()) * 16f * u
        val flipping = Path().apply {
            moveTo(bookX, groundY - 1.5f * u)
            quadraticTo(ctrlX, ctrlY, tipX, tipY)
            lineTo(tipX * 0.96f + bookX * 0.04f, tipY + 6.5f * u * (1f - 0.5f * sin(ease * PI.toFloat())))
            quadraticTo(ctrlX, ctrlY + 6.5f * u, bookX, groundY)
            close()
        }
        drawPath(flipping, color = palette.paperFill.copy(alpha = alpha * 0.95f))
        drawPath(
            flipping,
            color = palette.inkPrimary.copy(alpha = alpha * 0.8f),
            style = Stroke(width = 1.2f * u, join = StrokeJoin.Round)
        )
    }

    // Tiny text lines etched on left page
    for (row in 0..1) {
        val ly = groundY - (7.5f - row * 3.0f) * u
        drawLine(
            color = palette.inkFaint.copy(alpha = alpha * 0.7f),
            start = Offset(bookX - bookW * 0.72f, ly),
            end = Offset(bookX - bookW * 0.25f, ly - 1.2f * u),
            strokeWidth = 0.85f * u,
            cap = StrokeCap.Round
        )
    }

    // Soaring origami paper plane every ~6.4s
    val planeCycle = (t % 6.4f) / 6.4f
    if (planeCycle in 0.08f..0.88f) {
        val p = ((planeCycle - 0.08f) / 0.80f).coerceIn(0f, 1f)
        fun planePos(s: Float): Offset {
            val px = bookX + 12f * u + s * (w * 0.62f)
            val py = (groundY - 12f * u) - s * (h * 0.56f) - sin(s * PI.toFloat() * 1.4f) * 20f * u
            return Offset(px, py)
        }
        val curr = planePos(p)
        val prev = planePos((p - 0.015f).coerceAtLeast(0f))
        val angleDeg = Math.toDegrees(kotlin.math.atan2((curr.y - prev.y).toDouble(), (curr.x - prev.x).toDouble())).toFloat()
        val fade = (if (p < 0.14f) p / 0.14f else if (p > 0.76f) (1f - p) / 0.24f else 1f) * alpha

        // Soft dashed flight trail
        val trail = Path()
        val steps = 18
        val startS = (p - 0.36f).coerceAtLeast(0f)
        for (i in 0..steps) {
            val pt = planePos(startS + (p - startS) * (i / steps.toFloat()))
            if (i == 0) trail.moveTo(pt.x, pt.y) else trail.lineTo(pt.x, pt.y)
        }
        drawPath(
            path = trail,
            color = palette.inkFaint.copy(alpha = fade * 0.65f),
            style = Stroke(
                width = 1.0f * u,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5f * u, 5.5f * u))
            )
        )

        drawAmbientHalo(curr, (12f + 6f * palette.darkFactor) * u, palette.accentWarm, fade * (0.14f + 0.28f * palette.darkFactor))
        rotate(degrees = angleDeg, pivot = curr) {
            val plane = Path().apply {
                moveTo(curr.x + 11f * u, curr.y)
                lineTo(curr.x - 9f * u, curr.y - 5.8f * u)
                lineTo(curr.x - 5.5f * u, curr.y)
                lineTo(curr.x - 9f * u, curr.y + 4.8f * u)
                close()
            }
            drawPath(plane, color = palette.paperFill.copy(alpha = fade * 0.96f))
            drawPath(plane, color = palette.inkPrimary.copy(alpha = fade), style = Stroke(width = 1.2f * u, join = StrokeJoin.Round))
            drawLine(
                color = palette.accentWarm.copy(alpha = fade * 0.8f),
                start = Offset(curr.x + 10.5f * u, curr.y),
                end = Offset(curr.x - 5.5f * u, curr.y),
                strokeWidth = 1.0f * u
            )
        }
    }
}

/** Scene C: Sleeping curled cat beside a stack of books under a glowing desk lamp. */
internal fun DrawScope.drawSleepingCatLampScene(
    t: Float,
    palette: IdleStagePalette,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    val u = (h / 120f).coerceIn(0.65f, 1.5f)
    val groundY = h * 0.80f
    val center = w * 0.50f
    val lampBaseX = center - 34f * u
    val bulbPos = Offset(center - 10f * u, groundY - 62f * u)

    drawHorizonLine(groundY, palette.horizon, alpha)

    // Lamp light cone (warm amber fan in dark mode, delicate translucent line-shadow wash in light mode)
    val conePulse = 0.88f + 0.12f * sin(t * 1.4f)
    val conePath = Path().apply {
        moveTo(bulbPos.x - 10f * u, bulbPos.y)
        lineTo(bulbPos.x + 10f * u, bulbPos.y)
        lineTo(center + 64f * u, groundY)
        lineTo(center - 54f * u, groundY)
        close()
    }
    if (palette.darkFactor > 0.02f) {
        drawPath(
            path = conePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    palette.accentWarm.copy(alpha = alpha * 0.30f * conePulse * palette.darkFactor),
                    palette.accentWarm.copy(alpha = alpha * 0.08f * conePulse * palette.darkFactor),
                    Color.Transparent
                ),
                startY = bulbPos.y,
                endY = groundY
            )
        )
    }
    if (palette.darkFactor < 0.98f) {
        // Light mode delicate pencil hatch shadow rays
        val lightFade = (1f - palette.darkFactor) * alpha
        drawPath(
            path = conePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    palette.accentWarm.copy(alpha = lightFade * 0.11f),
                    Color.Transparent
                ),
                startY = bulbPos.y,
                endY = groundY
            )
        )
        drawLine(
            color = palette.inkFaint.copy(alpha = lightFade * 0.38f),
            start = Offset(bulbPos.x - 9f * u, bulbPos.y + 4f * u),
            end = Offset(center - 46f * u, groundY - 2f * u),
            strokeWidth = 0.8f * u,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * u, 6f * u))
        )
        drawLine(
            color = palette.inkFaint.copy(alpha = lightFade * 0.38f),
            start = Offset(bulbPos.x + 9f * u, bulbPos.y + 4f * u),
            end = Offset(center + 54f * u, groundY - 2f * u),
            strokeWidth = 0.8f * u,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * u, 6f * u))
        )
    }

    // Book stack under lamp
    drawBookStack(baseRightX = center - 4f * u, groundY = groundY, u = u, palette = palette, alpha = alpha)

    // Desk lamp arm & shade
    val lampBaseY = groundY - 22.5f * u
    drawLine(
        color = palette.inkPrimary.copy(alpha = alpha),
        start = Offset(lampBaseX - 8f * u, lampBaseY),
        end = Offset(lampBaseX + 8f * u, lampBaseY),
        strokeWidth = 2.6f * u,
        cap = StrokeCap.Round
    )
    val arm = Path().apply {
        moveTo(lampBaseX, lampBaseY)
        quadraticTo(lampBaseX - 10f * u, lampBaseY - 26f * u, bulbPos.x - 2f * u, bulbPos.y - 10f * u)
    }
    drawPath(arm, color = palette.inkPrimary.copy(alpha = alpha), style = Stroke(width = 2.0f * u, cap = StrokeCap.Round))
    val shade = Path().apply {
        moveTo(bulbPos.x - 12f * u, bulbPos.y)
        lineTo(bulbPos.x - 6f * u, bulbPos.y - 11f * u)
        lineTo(bulbPos.x + 6f * u, bulbPos.y - 11f * u)
        lineTo(bulbPos.x + 12f * u, bulbPos.y)
        close()
    }
    drawPath(shade, color = palette.inkPrimary.copy(alpha = alpha))
    drawAmbientHalo(bulbPos, 24f * u, palette.accentWarm, alpha * (0.18f + 0.34f * palette.darkFactor) * conePulse)
    drawCircle(
        color = palette.accentWarm.copy(alpha = alpha * 0.95f),
        radius = 3.2f * u,
        center = Offset(bulbPos.x, bulbPos.y + 1.0f * u)
    )

    // Sleeping curled cat beside books with soft breathing motion
    val catCenterX = center + 24f * u
    val breath = 1f + 0.042f * sin(t * 2.0f)
    val tailSway = sin(t * 1.6f) * 3.2f * u

    withTransform({
        scale(scaleX = 1f, scaleY = breath, pivot = Offset(catCenterX, groundY))
    }) {
        // Soft body
        drawOval(
            color = palette.inkPrimary.copy(alpha = alpha),
            topLeft = Offset(catCenterX - 19f * u, groundY - 19f * u),
            size = Size(36f * u, 19.5f * u)
        )
        // Curled head
        val headX = catCenterX - 14f * u
        val headY = groundY - 11.5f * u
        drawCircle(
            color = palette.inkPrimary.copy(alpha = alpha),
            radius = 8.8f * u,
            center = Offset(headX, headY)
        )
        // Ears
        val earL = Path().apply {
            moveTo(headX - 6.8f * u, headY - 4f * u)
            lineTo(headX - 5.2f * u, headY - 12.2f * u)
            lineTo(headX - 0.5f * u, headY - 7.5f * u)
            close()
        }
        val earR = Path().apply {
            moveTo(headX + 0.8f * u, headY - 7.5f * u)
            lineTo(headX + 4.8f * u, headY - 12f * u)
            lineTo(headX + 6.4f * u, headY - 4.2f * u)
            close()
        }
        drawPath(earL, color = palette.inkPrimary.copy(alpha = alpha))
        drawPath(earR, color = palette.inkPrimary.copy(alpha = alpha))
        // Closed serene crescent eye
        drawArc(
            color = palette.paperFill.copy(alpha = alpha * 0.9f),
            startAngle = 15f,
            sweepAngle = 145f,
            useCenter = false,
            topLeft = Offset(headX - 4.2f * u, headY - 1.5f * u),
            size = Size(4.4f * u, 3.2f * u),
            style = Stroke(width = 1.1f * u, cap = StrokeCap.Round)
        )
    }

    // Gently swaying tail tip
    val tail = Path().apply {
        moveTo(catCenterX + 15f * u, groundY - 3.5f * u)
        cubicTo(
            catCenterX + 26f * u, groundY - 2f * u,
            catCenterX + 28f * u + tailSway, groundY - 11f * u,
            catCenterX + 21f * u + tailSway, groundY - 13.5f * u
        )
    }
    drawPath(tail, color = palette.inkPrimary.copy(alpha = alpha), style = Stroke(width = 3.0f * u, cap = StrokeCap.Round))

    // Floating tiny sleep dust motes / subtle "z" arcs
    for (i in 0..1) {
        val zp = ((t * 0.28f + i * 0.5f) % 1f)
        val za = sin(zp * PI.toFloat()) * alpha * 0.65f
        val zx = catCenterX - 18f * u + sin(zp * 4f) * 5f * u + i * 6f * u
        val zy = groundY - 28f * u - zp * 22f * u
        drawMiniZ(Offset(zx, zy), (3.4f + zp * 2.0f) * u, palette.inkSecondary.copy(alpha = za))
    }

    // One lazy dust speck inside light cone
    val dustX = bulbPos.x + sin(t * 0.7f) * 18f * u
    val dustY = bulbPos.y + 18f * u + cos(t * 0.55f) * 10f * u
    drawCircle(
        color = palette.accentWarm.copy(alpha = alpha * (0.35f + 0.45f * palette.darkFactor)),
        radius = 1.5f * u,
        center = Offset(dustX, dustY)
    )
}

private fun DrawScope.drawMiniZ(center: Offset, sizePx: Float, color: Color) {
    val half = sizePx * 0.5f
    val path = Path().apply {
        moveTo(center.x - half, center.y - half)
        lineTo(center.x + half, center.y - half)
        lineTo(center.x - half, center.y + half)
        lineTo(center.x + half, center.y + half)
    }
    drawPath(path, color = color, style = Stroke(width = 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Scene D: Two scarfed little skaters gliding across a smooth book-spine ice surface. */
internal fun DrawScope.drawSkatingBookwormsScene(
    t: Float,
    palette: IdleStagePalette,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    val u = (h / 120f).coerceIn(0.65f, 1.5f)
    val iceY = h * 0.79f

    // Book-spine ice surface band
    drawRoundRect(
        color = palette.paperFill.copy(alpha = alpha * (0.65f + 0.25f * palette.darkFactor)),
        topLeft = Offset(w * 0.08f, iceY),
        size = Size(w * 0.84f, 6.5f * u),
        cornerRadius = CornerRadius(3.2f * u, 3.2f * u)
    )
    drawHorizonLine(iceY, palette.horizon, alpha)
    // Subtle spine notch ticks on the ice rim
    for (i in 1..6) {
        val sx = w * (0.12f + i * 0.11f)
        drawLine(
            color = palette.inkFaint.copy(alpha = alpha * 0.45f),
            start = Offset(sx, iceY + 1.5f * u),
            end = Offset(sx, iceY + 5f * u),
            strokeWidth = 0.9f * u
        )
    }

    // Falling gentle snow / light dust specks
    for (i in 0..8) {
        val seed = i * 1.73f
        val px = w * (((i * 0.115f) + 0.04f * sin(t * 0.6f + seed)) % 0.92f + 0.04f)
        val py = ((t * (11f + (i % 3) * 4f) + i * 19f) % (iceY - 4f * u))
        val c = if (i % 3 == 0) palette.accentWarm else palette.inkSecondary
        drawCircle(
            color = c.copy(alpha = alpha * (0.28f + 0.30f * palette.darkFactor)),
            radius = (1.1f + (i % 2) * 0.7f) * u,
            center = Offset(px, py)
        )
    }

    // Two skaters gliding in opposite gentle arcs
    fun skaterPos(time: Float, idx: Int): Offset {
        val speed = if (idx == 0) 0.56f else 0.44f
        val phase = time * speed + idx * PI.toFloat()
        val x = w * (0.5f + (if (idx == 0) 0.28f else 0.23f) * sin(phase))
        val y = iceY - (if (idx == 0) 2.2f else 5.5f) * u + sin(phase * 2f) * 2.2f * u
        return Offset(x, y)
    }

    for (idx in 0..1) {
        val scarfColor = if (idx == 0) palette.scarfAccent else palette.accentCool
        // Fading thin curved arc skate trail
        val trail = Path()
        val segments = 16
        for (s in 0..segments) {
            val pt = skaterPos(t - (segments - s) * 0.09f, idx)
            if (s == 0) trail.moveTo(pt.x, iceY + 1.0f * u) else trail.lineTo(pt.x, iceY + 1.0f * u + (pt.y - iceY) * 0.18f)
        }
        drawPath(
            trail,
            color = scarfColor.copy(alpha = alpha * 0.38f),
            style = Stroke(width = 1.2f * u, cap = StrokeCap.Round)
        )

        val pos = skaterPos(t, idx)
        val prev = skaterPos(t - 0.05f, idx)
        val dir = if (pos.x >= prev.x) 1f else -1f
        val lean = dir * 10f

        drawAmbientHalo(Offset(pos.x, pos.y - 16f * u), 22f * u, scarfColor, alpha * (0.08f + 0.12f * palette.darkFactor))
        rotate(degrees = lean, pivot = pos) {
            // Skates & legs
            drawLine(
                color = palette.inkPrimary.copy(alpha = alpha),
                start = Offset(pos.x - 1.5f * u, pos.y - 11f * u),
                end = Offset(pos.x - 3f * u, pos.y - 1f * u),
                strokeWidth = 2.0f * u,
                cap = StrokeCap.Round
            )
            drawLine(
                color = palette.inkPrimary.copy(alpha = alpha * 0.85f),
                start = Offset(pos.x + 1.5f * u, pos.y - 11f * u),
                end = Offset(pos.x + 4f * u, pos.y - 3f * u),
                strokeWidth = 2.0f * u,
                cap = StrokeCap.Round
            )
            // Tiny skate blade gleam
            drawLine(
                color = palette.inkSecondary.copy(alpha = alpha * 0.85f),
                start = Offset(pos.x - 6f * u, pos.y),
                end = Offset(pos.x + 1f * u, pos.y),
                strokeWidth = 1.2f * u,
                cap = StrokeCap.Round
            )
            // Rounded cozy cloak body
            val cloak = Path().apply {
                moveTo(pos.x - 4.5f * u, pos.y - 22f * u)
                lineTo(pos.x + 4.5f * u, pos.y - 22f * u)
                lineTo(pos.x + 7f * u, pos.y - 10f * u)
                lineTo(pos.x - 7f * u, pos.y - 10f * u)
                close()
            }
            drawPath(cloak, color = palette.inkPrimary.copy(alpha = alpha))
            // Head
            drawCircle(
                color = palette.inkPrimary.copy(alpha = alpha),
                radius = 5.6f * u,
                center = Offset(pos.x, pos.y - 27.5f * u)
            )
            // Flowing scarf tail
            val wave = sin(t * 4.5f + idx * 1.9f) * 3.0f * u
            val scarf = Path().apply {
                moveTo(pos.x - dir * 1f * u, pos.y - 21.8f * u)
                quadraticTo(
                    pos.x - dir * 10f * u,
                    pos.y - 20f * u + wave,
                    pos.x - dir * 18f * u,
                    pos.y - 15.5f * u - wave * 0.4f
                )
            }
            drawPath(scarf, color = scarfColor.copy(alpha = alpha * 0.92f), style = Stroke(width = 2.4f * u, cap = StrokeCap.Round))
        }
    }
}

/** Scene E: Cozy steaming teacup, stacked books, and a fluttering butterfly / glowing firefly. */
internal fun DrawScope.drawTeaReadingTimeScene(
    t: Float,
    palette: IdleStagePalette,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    val u = (h / 120f).coerceIn(0.65f, 1.5f)
    val groundY = h * 0.80f
    val bookRightX = w * 0.45f
    val cupX = w * 0.57f

    drawAmbientHalo(Offset(cupX, groundY - 26f * u), 38f * u, palette.accentWarm, alpha * (0.10f + 0.14f * palette.darkFactor))
    drawHorizonLine(groundY, palette.horizon, alpha)

    // Stack of books
    drawBookStack(baseRightX = bookRightX, groundY = groundY, u = u, palette = palette, alpha = alpha)

    // Ceramic teacup & saucer
    drawLine(
        color = palette.inkSecondary.copy(alpha = alpha * 0.9f),
        start = Offset(cupX - 15f * u, groundY - 1.2f * u),
        end = Offset(cupX + 15f * u, groundY - 1.2f * u),
        strokeWidth = 2.0f * u,
        cap = StrokeCap.Round
    )
    // Handle
    drawArc(
        color = palette.inkPrimary.copy(alpha = alpha),
        startAngle = -85f,
        sweepAngle = 170f,
        useCenter = false,
        topLeft = Offset(cupX + 8.5f * u, groundY - 19f * u),
        size = Size(9.5f * u, 11.5f * u),
        style = Stroke(width = 1.9f * u, cap = StrokeCap.Round)
    )
    val cupPath = Path().apply {
        moveTo(cupX - 11.5f * u, groundY - 21f * u)
        lineTo(cupX + 11.5f * u, groundY - 21f * u)
        cubicTo(
            cupX + 11f * u, groundY - 4f * u,
            cupX + 6f * u, groundY - 2f * u,
            cupX, groundY - 2f * u
        )
        cubicTo(
            cupX - 6f * u, groundY - 2f * u,
            cupX - 11f * u, groundY - 4f * u,
            cupX - 11.5f * u, groundY - 21f * u
        )
        close()
    }
    drawPath(cupPath, color = palette.paperFill.copy(alpha = alpha * 0.94f))
    drawPath(cupPath, color = palette.inkPrimary.copy(alpha = alpha), style = Stroke(width = 1.5f * u, join = StrokeJoin.Round))
    // Tiny tea meniscus highlight
    drawLine(
        color = palette.accentWarm.copy(alpha = alpha * 0.7f),
        start = Offset(cupX - 8f * u, groundY - 19f * u),
        end = Offset(cupX + 8f * u, groundY - 19f * u),
        strokeWidth = 1.2f * u,
        cap = StrokeCap.Round
    )

    // 3 soft S-curve curling steam lines rising and fading
    for (i in 0..2) {
        val sp = ((t * 0.36f + i * 0.33f) % 1f)
        val steamAlpha = sin(sp * PI.toFloat()).coerceIn(0f, 1f) * alpha * 0.62f
        val baseX = cupX + (i - 1) * 5.8f * u
        val startY = groundY - 24f * u - sp * 10f * u
        val sway = sin(t * 2.1f + i * 1.6f) * 5.5f * u
        val steamPath = Path().apply {
            moveTo(baseX, startY)
            cubicTo(
                baseX - sway, startY - 12f * u,
                baseX + sway * 1.2f, startY - 24f * u,
                baseX + sway * 0.3f, startY - 36f * u
            )
        }
        drawPath(
            steamPath,
            color = palette.inkSecondary.copy(alpha = steamAlpha),
            style = Stroke(width = 1.3f * u, cap = StrokeCap.Round)
        )
    }

    // Orbiting butterfly (light mode) / softly glowing firefly (dark mode)
    val orbit = t * 0.92f
    val fx = w * 0.50f + 46f * u * cos(orbit)
    val fy = groundY - 48f * u + 16f * u * sin(orbit * 2f)
    val flap = abs(sin(t * 9.5f))

    if (palette.darkFactor > 0.05f) {
        val pulse = 0.65f + 0.35f * sin(t * 4.5f)
        val glowA = alpha * palette.darkFactor * pulse
        drawAmbientHalo(Offset(fx, fy), 18f * u, palette.accentWarm, glowA * 0.65f)
        // Delicate spark dot trailing behind
        val prevFx = w * 0.50f + 46f * u * cos(orbit - 0.18f)
        val prevFy = groundY - 48f * u + 16f * u * sin((orbit - 0.18f) * 2f)
        drawCircle(
            color = palette.accentWarm.copy(alpha = glowA * 0.38f),
            radius = 1.4f * u,
            center = Offset(prevFx, prevFy)
        )
        drawCircle(
            color = palette.accentWarm.copy(alpha = alpha * palette.darkFactor),
            radius = 2.6f * u,
            center = Offset(fx, fy)
        )
    }
    if (palette.darkFactor < 0.95f) {
        val bfAlpha = alpha * (1f - palette.darkFactor)
        val wingW = (3.0f + 3.2f * flap) * u
        drawOval(
            color = palette.accentCool.copy(alpha = bfAlpha * 0.85f),
            topLeft = Offset(fx - wingW - 0.6f * u, fy - 4.4f * u),
            size = Size(wingW, 5.2f * u)
        )
        drawOval(
            color = palette.accentWarm.copy(alpha = bfAlpha * 0.85f),
            topLeft = Offset(fx + 0.6f * u, fy - 4.4f * u),
            size = Size(wingW, 5.2f * u)
        )
        drawLine(
            color = palette.inkPrimary.copy(alpha = bfAlpha),
            start = Offset(fx, fy - 3.6f * u),
            end = Offset(fx, fy + 2.8f * u),
            strokeWidth = 1.1f * u,
            cap = StrokeCap.Round
        )
    }
}

/** Scene F: Flowing soundwave horizon with gently bobbing ribbon bookmarks & rhythm dots. */
internal fun DrawScope.drawSoundwaveBookmarksScene(
    t: Float,
    isPlayingAudio: Boolean,
    palette: IdleStagePalette,
    alpha: Float
) {
    val w = size.width
    val h = size.height
    val u = (h / 120f).coerceIn(0.65f, 1.5f)
    val midY = h * 0.66f
    val energy = if (isPlayingAudio) 1.0f else 0.58f
    val speed = if (isPlayingAudio) 2.6f else 1.4f

    // Soft rhythmic ambient glows behind wave peaks
    val pulseA = 0.55f + 0.45f * sin(t * speed)
    drawAmbientHalo(Offset(w * 0.32f, midY - 12f * u), 44f * u, palette.accentWarm, alpha * (0.10f + 0.14f * palette.darkFactor) * pulseA)
    drawAmbientHalo(Offset(w * 0.68f, midY - 8f * u), 40f * u, palette.accentCool, alpha * (0.10f + 0.12f * palette.darkFactor) * (1.1f - pulseA * 0.4f))

    // 3 overlapping harmonic sine waves
    val waves = listOf(
        Triple(10.5f * energy, 2.3f, palette.inkPrimary to 0.72f),
        Triple(7.5f * energy, 3.1f, palette.accentCool to 0.65f),
        Triple(5.0f * energy, 1.7f, palette.inkFaint to 0.50f)
    )
    waves.forEachIndexed { idx, (ampDp, freq, colorPair) ->
        val path = Path()
        val steps = 64
        for (i in 0..steps) {
            val nx = i / steps.toFloat()
            val x = w * (0.04f + nx * 0.92f)
            val envelope = sin(nx * PI.toFloat())
            val y = midY + sin(nx * PI.toFloat() * 2f * freq - t * speed * (0.9f + idx * 0.25f) + idx * 1.4f) * ampDp * u * envelope
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = colorPair.first.copy(alpha = alpha * colorPair.second),
            style = Stroke(width = (1.6f - idx * 0.3f) * u, cap = StrokeCap.Round)
        )
    }

    // 5 hovering swallowtail ribbon bookmarks gently bobbing with the audio pulse
    val anchors = listOf(0.24f, 0.37f, 0.50f, 0.63f, 0.76f)
    val baseHeights = listOf(22f, 30f, 36f, 27f, 20f)
    anchors.forEachIndexed { i, frac ->
        val beat = sin(t * speed * 1.25f + i * 1.15f) * 5.5f * u * energy
        val bx = w * frac
        val bottomY = midY - 10f * u + beat
        val bh = baseHeights[i] * u
        val bw = 8.2f * u
        val topY = bottomY - bh
        val bmColor = when (i % 3) {
            0 -> palette.scarfAccent
            1 -> palette.accentCool
            else -> palette.accentWarm
        }
        val bmPath = Path().apply {
            moveTo(bx - bw * 0.5f, topY)
            lineTo(bx + bw * 0.5f, topY)
            lineTo(bx + bw * 0.5f, bottomY)
            lineTo(bx, bottomY - 4.2f * u)
            lineTo(bx - bw * 0.5f, bottomY)
            close()
        }
        drawPath(bmPath, color = bmColor.copy(alpha = alpha * (0.24f + 0.14f * palette.darkFactor)))
        drawPath(
            bmPath,
            color = bmColor.copy(alpha = alpha * 0.88f),
            style = Stroke(width = 1.2f * u, join = StrokeJoin.Round)
        )
        // Tiny eyelet hole dot near top
        drawCircle(
            color = palette.paperFill.copy(alpha = alpha * 0.9f),
            radius = 1.2f * u,
            center = Offset(bx, topY + 4.5f * u)
        )
        // Companion glowing rhythm dot floating above each bookmark
        val dotY = topY - (7f + 4f * abs(sin(t * speed * 1.1f + i))) * u
        drawAmbientHalo(Offset(bx, dotY), 7.5f * u, bmColor, alpha * (0.16f + 0.28f * palette.darkFactor))
        drawCircle(
            color = bmColor.copy(alpha = alpha * 0.85f),
            radius = (1.6f + (if (isPlayingAudio) 0.5f else 0f)) * u,
            center = Offset(bx, dotY)
        )
    }
}
