package com.fopgang.umpooling.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.darkBrandBackdrop(): Modifier {
    if (!LocalBrandPalette.current.dark) return this
    val colors = MaterialTheme.colorScheme
    return drawWithCache {
        val top = Brush.radialGradient(
            listOf(colors.primary.copy(alpha = .19f), Color.Transparent),
            Offset(0f, 0f), radius = (size.width * .75f).coerceAtLeast(1f),
        )
        val side = Brush.radialGradient(
            listOf(colors.primary.copy(alpha = .22f), Color.Transparent),
            Offset(size.width, size.height * .32f), radius = (size.width * .68f).coerceAtLeast(1f),
        )
        val lower = Brush.radialGradient(
            listOf(colors.tertiary.copy(alpha = .12f), Color.Transparent),
            Offset(0f, size.height * .8f), radius = (size.width * .72f).coerceAtLeast(1f),
        )
        onDrawBehind {
            drawRect(colors.background)
            drawRect(top)
            drawRect(side)
            drawRect(lower)
        }
    }
}

@Composable
internal fun Modifier.darkBrandGlass(shape: Shape, highlighted: Boolean = false, outlined: Boolean = true): Modifier {
    if (!LocalBrandPalette.current.dark) return this
    val colors = MaterialTheme.colorScheme
    val warmth = if (highlighted) .14f else .05f
    val fill = background(
        Brush.linearGradient(listOf(
            lerp(colors.surfaceVariant, colors.primary, warmth),
            colors.surface,
            lerp(colors.surfaceVariant, colors.primary, warmth * .7f),
        )),
        shape,
    )
    if (!outlined) return fill
    return fill.border(
        1.dp,
        Brush.linearGradient(listOf(
            colors.primary.copy(alpha = if (highlighted) .65f else .37f),
            colors.outline.copy(alpha = .21f),
            colors.primary.copy(alpha = if (highlighted) .5f else .26f),
        )),
        shape,
    )
}

@Composable
internal fun Modifier.darkBrandAction(shape: Shape): Modifier {
    if (!LocalBrandPalette.current.dark) return this
    val colors = MaterialTheme.colorScheme
    return background(Brush.linearGradient(listOf(colors.tertiary, colors.primary)), shape)
        .border(1.dp, colors.onSurface.copy(alpha = .24f), shape)
}
