package com.slskdandroid.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Container-transform key for a peer: their row in Search / Downloads / Uploads grows into their
 * Users / Browse / Chat page when one of the row's Info / Browse / Chat actions is used.
 */
fun peerTransformKey(username: String): String = "peer-$username"

/**
 * An expand/collapse chevron that *rotates* (expressive spatial spring) instead of swapping
 * between up/down icons. [contentDescription] keeps the existing "Expand …" / "Collapse …" labels.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpandChevron(
    expanded: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "chevron",
    )
    Icon(
        imageVector = Icons.Filled.KeyboardArrowDown,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.rotate(rotation),
    )
}

/**
 * Bottom space a list needs so its last rows can scroll clear of a visible [SelectionToolbar].
 */
val SelectionToolbarClearance: Dp = 96.dp

/**
 * The multi-select action surface: an M3 Expressive horizontal floating toolbar with the primary
 * action as its FAB. It springs up from the bottom edge while [visible] and back down when the
 * selection is cleared. Place it in a `Scaffold`'s `floatingActionButton` slot with
 * `FabPosition.Center`, and pad the list by [SelectionToolbarClearance] while visible.
 *
 * - [summary]: what is selected ("3 files · 24 MB").
 * - [onClear]: leaves selection; [clearLabel] is its accessible label (the old "Clear" button's text).
 * - [primaryIcon]/[primaryLabel]/[onPrimary]: the FAB (e.g. Download / Remove).
 * - [actions]: any secondary actions (e.g. Downloads' "Cancel"), drawn after the summary.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SelectionToolbar(
    visible: Boolean,
    summary: String,
    clearLabel: String,
    onClear: () -> Unit,
    primaryIcon: ImageVector,
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically(spatial) { it } + fadeIn(effects) +
            scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.8f),
        exit = slideOutVertically(spatial) { it } + fadeOut(effects) +
            scaleOut(MaterialTheme.motionScheme.fastSpatialSpec(), targetScale = 0.8f),
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
            floatingActionButton = {
                FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = onPrimary) {
                    Icon(primaryIcon, contentDescription = primaryLabel)
                }
            },
        ) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, contentDescription = clearLabel)
            }
            Text(
                summary,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .widthIn(max = 200.dp)
                    .padding(end = 8.dp),
            )
            actions()
        }
    }
}

/**
 * A centred expressive [LoadingIndicator] (the morphing-shape loader) with an optional [message]
 * under it. Replaces bare circular spinners for full-area loading states.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CenteredLoading(
    message: String?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LoadingIndicator()
            if (message != null) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
