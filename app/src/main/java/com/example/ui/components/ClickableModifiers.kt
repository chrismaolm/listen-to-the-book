package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clickable modifier with subtle press bounce and bounded ripple strictly clipped to [shape].
 * Modifier order is strictly: graphicsLayer (bounce) -> shadow(clip = false) -> clip(shape)
 * -> background -> optional border -> clickable(indication = ripple(bounded = true)).
 */
fun Modifier.bouncyClickable(
    shape: Shape = RectangleShape,
    backgroundColor: Color = Color.Unspecified,
    borderWidth: Dp = 0.dp,
    borderColor: Color = Color.Transparent,
    shadowElevation: Dp = 0.dp,
    enabled: Boolean = true,
    pressedScale: Float = 0.985f,
    rippleColor: Color = Color.Unspecified,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bouncyScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (shadowElevation > 0.dp) {
                Modifier.shadow(elevation = shadowElevation, shape = shape, clip = false)
            } else {
                Modifier
            }
        )
        .clip(shape)
        .then(
            if (backgroundColor != Color.Unspecified) {
                Modifier.background(backgroundColor, shape)
            } else {
                Modifier
            }
        )
        .then(
            if (borderWidth > 0.dp && borderColor != Color.Transparent) {
                Modifier.border(width = borderWidth, color = borderColor, shape = shape)
            } else {
                Modifier
            }
        )
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true, color = rippleColor),
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Combined click + long-click modifier with subtle press bounce and bounded ripple strictly
 * clipped to [shape], enforcing shadow -> clip(shape) -> background -> border -> combinedClickable.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bouncyCombinedClickable(
    shape: Shape,
    backgroundColor: Color = Color.Unspecified,
    borderWidth: Dp = 0.dp,
    borderColor: Color = Color.Transparent,
    shadowElevation: Dp = 0.dp,
    enabled: Boolean = true,
    pressedScale: Float = 0.985f,
    rippleColor: Color = Color.Unspecified,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bouncyCombinedScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (shadowElevation > 0.dp) {
                Modifier.shadow(elevation = shadowElevation, shape = shape, clip = false)
            } else {
                Modifier
            }
        )
        .clip(shape)
        .then(
            if (backgroundColor != Color.Unspecified) {
                Modifier.background(backgroundColor, shape)
            } else {
                Modifier
            }
        )
        .then(
            if (borderWidth > 0.dp && borderColor != Color.Transparent) {
                Modifier.border(width = borderWidth, color = borderColor, shape = shape)
            } else {
                Modifier
            }
        )
        .combinedClickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true, color = rippleColor),
            enabled = enabled,
            onLongClick = onLongClick,
            onClick = onClick
        )
}
