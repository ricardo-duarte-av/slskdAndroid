package com.slskdandroid.core.designsystem.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Whether the nested cards use the accent tint (true) or the neutral surface ladder (false).
 * Provided by `SlskdTheme` from the user's Settings → Card style choice, so all three screens
 * (Search, Downloads, Uploads) switch together. Defaults to neutral.
 */
val LocalUseAccentCards = staticCompositionLocalOf { false }

/**
 * Container color for a row of a peer → folder → file result group at [depth] (peer 0, folder 1,
 * file 2): the same hue at deepening tonality. Used by [resultGroupColors], so Search, Downloads
 * and Uploads read identically. Follows [LocalUseAccentCards]: either Material 3's neutral surface
 * tonal ladder or a primary-accent tint that deepens with depth.
 */
@Composable
fun nestedCardColor(depth: Int): Color =
    if (LocalUseAccentCards.current) accentCardColor(depth) else neutralCardColor(depth)

/** Neutral surface tonal ladder (subtly primary-tinted under dynamic color). */
@Composable
private fun neutralCardColor(depth: Int): Color = when (depth) {
    0 -> MaterialTheme.colorScheme.surfaceContainerLow
    1 -> MaterialTheme.colorScheme.surfaceContainerHigh
    else -> MaterialTheme.colorScheme.surfaceContainerHighest
}

/**
 * Content color paired with [nestedCardColor] at the same [depth].
 *
 * For the neutral ladder this is `onSurface`; for the accent tint, whose blended container has no
 * built-in `on*` partner, it is blended toward `onPrimaryContainer` by the same fraction.
 */
@Composable
fun nestedCardContentColor(depth: Int): Color =
    if (LocalUseAccentCards.current) accentCardContentColor(depth) else MaterialTheme.colorScheme.onSurface

/** How strongly the accent tint is mixed into the surface at each depth. */
private fun accentFraction(depth: Int): Float = when (depth) {
    0 -> 0.06f
    1 -> 0.12f
    else -> 0.20f
}

/**
 * Accent container: `primaryContainer` blended over the surface, deepening with depth.
 *
 * Blends toward **primaryContainer**, not `primary`. Both endpoints of this interpolation are a
 * valid Material pair (`surface`/`onSurface` and `primaryContainer`/`onPrimaryContainer`), so
 * blending container and content in lockstep (see [accentCardContentColor]) keeps a legible
 * pairing at every fraction. Blending toward `primary` had no `on*` partner to travel with, which
 * left `onSurface` text sitting on an increasingly primary-tinted background at depth 2.
 */
@Composable
private fun accentCardColor(depth: Int): Color = lerp(
    MaterialTheme.colorScheme.surface,
    MaterialTheme.colorScheme.primaryContainer,
    accentFraction(depth),
)

/** The `on*` partner of [accentCardColor], blended by the same fraction so the pairing holds. */
@Composable
private fun accentCardContentColor(depth: Int): Color = lerp(
    MaterialTheme.colorScheme.onSurface,
    MaterialTheme.colorScheme.onPrimaryContainer,
    accentFraction(depth),
)
