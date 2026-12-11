/*
 * Copyright 2025-2026 The FairScan authors
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.fairscan.app.ui.theme

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass container combining cool-slate translucent layering,
 * a subtle top-to-bottom specular sheen, and a 1dp hairline border.
 * On Android 12+ (API 31+), an optional subtle frosted backing layer is applied
 * when [enableBackingBlur] is true.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    darkChrome: Boolean = LocalIsDarkTheme.current,
    onCameraCanvas: Boolean = false,
    elevation: Dp = 6.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    enableBackingBlur: Boolean = false,
    contentColor: Color = if (onCameraCanvas || darkChrome) Color(0xFFF8FAFC) else Color(0xFF0F172A),
    content: @Composable BoxScope.() -> Unit,
) {
    val bgBrush = when {
        onCameraCanvas -> Brush.verticalGradient(listOf(GlassCameraTop, GlassCameraBottom))
        darkChrome -> Brush.verticalGradient(listOf(GlassDarkTop, GlassDarkBottom))
        else -> Brush.verticalGradient(listOf(GlassLightTop, GlassLightBottom))
    }

    val borderBrush = when {
        onCameraCanvas -> Brush.verticalGradient(
            listOf(GlassCameraBorder, Color(0x14FFFFFF))
        )
        darkChrome -> Brush.verticalGradient(
            listOf(GlassDarkBorder, GlassDarkInnerBorder)
        )
        else -> Brush.verticalGradient(
            listOf(GlassLightBorder, GlassLightInnerBorder)
        )
    }

    val shadowColor = if (darkChrome || onCameraCanvas) {
        Color.Black.copy(alpha = 0.45f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.08f)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
                clip = false,
            )
            .clip(shape)
    ) {
        if (enableBackingBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .blur(18.dp)
                    .background(bgBrush)
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(bgBrush)
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .border(BorderStroke(1.dp, borderBrush), shape)
        )

        Box(
            modifier = Modifier.padding(contentPadding),
            content = {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    content()
                }
            }
        )
    }
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    darkChrome: Boolean = LocalIsDarkTheme.current,
    onCameraCanvas: Boolean = false,
    elevation: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    LiquidGlassSurface(
        modifier = modifier,
        shape = CircleShape,
        darkChrome = darkChrome,
        onCameraCanvas = onCameraCanvas,
        elevation = elevation,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val surfaceColor = if (isDark) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0FFFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0)))
    }
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.35f) else Color(0xFF0F172A).copy(alpha = 0.05f)

    Box(
        modifier = modifier
            .shadow(
                elevation = 2.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, borderBrush, shape)
            .padding(contentPadding),
        content = {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                content()
            }
        }
    )
}

@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 42.dp,
    onCameraCanvas: Boolean = false,
    contentColor: Color = if (onCameraCanvas || LocalIsDarkTheme.current) Color(0xFFF8FAFC) else Color(0xFF0F172A),
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(stiffness = 700f),
        label = "glassIconScale"
    )

    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = CircleShape,
        onCameraCanvas = onCameraCanvas,
        elevation = 4.dp,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
