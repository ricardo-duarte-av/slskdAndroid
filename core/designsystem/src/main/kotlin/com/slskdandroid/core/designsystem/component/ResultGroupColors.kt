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

/**
 * Neutral tonal ladder (subtly primary-tinted under dynamic color).
 *
 * Starts at `surfaceContainerHighest` — the strongest neutral container role — so even the
 * shallowest level stands clear of the `surface` screen background; the low/high container roles
 * sit one tone step off `surface` and read as blank space in both light and dark. Deeper levels
 * step further toward `onSurface`: darker in light mode, lighter in dark mode, so the contrast
 * against the background grows with depth either way while `onSurface` text stays legible.
 */
@Composable
private fun neutralCardColor(depth: Int): Color = lerp(
    MaterialTheme.colorScheme.surfaceContainerHighest,
    MaterialTheme.colorScheme.onSurface,
    neutralFraction(depth),
)

/** How far each depth steps from `surfaceContainerHighest` toward `onSurface`. */
private fun neutralFraction(depth: Int): Float = when (depth) {
    0 -> 0.0f
    1 -> 0.06f
    else -> 0.12f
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
    0 -> 0.35f
    1 -> 0.55f
    else -> 0.75f
}

/**
 * Accent container: `primaryContainer` blended over `surfaceContainerHigh`, deepening with depth.
 * Starting from a container role (not `surface`) and mixing in a third or more keeps even the
 * shallowest level visibly off the screen background.
 *
 * Blends toward **primaryContainer**, not `primary`. Both endpoints of this interpolation are a
 * valid Material pair (`surfaceContainerHigh`/`onSurface` and `primaryContainer`/`onPrimaryContainer`), so
 * blending container and content in lockstep (see [accentCardContentColor]) keeps a legible
 * pairing at every fraction. Blending toward `primary` had no `on*` partner to travel with, which
 * left `onSurface` text sitting on an increasingly primary-tinted background at depth 2.
 */
@Composable
private fun accentCardColor(depth: Int): Color = lerp(
    MaterialTheme.colorScheme.surfaceContainerHigh,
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
