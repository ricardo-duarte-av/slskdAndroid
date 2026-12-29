package com.slskdandroid.core.designsystem.component

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * The [SharedTransitionScope] that wraps the app's `NavHost` (provided by `SlskdApp`). Null in
 * previews and tests, where every transform modifier below is a no-op.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The visibility scope of the current *navigation destination* (a `composable { }` entry). */
val LocalNavAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * The visibility scope of the current *in-screen level* (see [PredictiveBackAnimatedContent]):
 * Chat list ↔ thread, Rooms list ↔ room ↔ find, Browse tree ↔ files, Users prompt ↔ profile.
 */
val LocalContentAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Which transition a transform rides on: a destination change, or an in-screen level change. */
enum class TransformLevel { Navigation, Content }

/**
 * Exposes a destination's [AnimatedVisibilityScope] to the transform modifiers. Wrap each
 * `composable { }` body in this: `composable(ROUTE) { ProvideNavAnimatedVisibilityScope(this) { … } }`.
 */
@Composable
fun ProvideNavAnimatedVisibilityScope(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides scope, content = content)
}

/**
 * Material container transform: this element and the element with the same [key] in the other
 * destination/level share one container that morphs bounds (expressive spatial spring) and
 * cross-fades content in between. Put it on the source (a row, button or FAB) and on the
 * destination's root. Without a matching partner, or outside a [LocalSharedTransitionScope], it
 * does nothing: the destination falls back to its plain enter/exit transition.
 *
 * Because navigation and in-screen predictive back both *seek* the underlying transition, the
 * back gesture runs this transform in reverse, following the finger.
 *
 * [shape] clips the morphing container (pass the source's shape, e.g. a FAB's or a list segment's).
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.containerTransform(
    key: Any,
    shape: Shape = RectangleShape,
    level: TransformLevel = TransformLevel.Navigation,
): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = visibilityScopeFor(level) ?: return this
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    return with(shared) {
        this@containerTransform.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            enter = fadeIn(effects),
            exit = fadeOut(effects),
            boundsTransform = BoundsTransform { _, _ -> spatial },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/**
 * A shared *element* (same content on both sides, e.g. an avatar or a title): it moves and resizes
 * between its two positions instead of cross-fading. No-op without a scope, like [containerTransform].
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.sharedElementTransition(
    key: Any,
    level: TransformLevel = TransformLevel.Navigation,
): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = visibilityScopeFor(level) ?: return this
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    return with(shared) {
        this@sharedElementTransition.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            boundsTransform = BoundsTransform { _, _ -> spatial },
        )
    }
}

@Composable
private fun visibilityScopeFor(level: TransformLevel): AnimatedVisibilityScope? = when (level) {
    TransformLevel.Navigation -> LocalNavAnimatedVisibilityScope.current
    TransformLevel.Content -> LocalContentAnimatedVisibilityScope.current
}

/**
 * In-screen level switching (list ↔ detail) driven by a seekable transition, so system back runs
 * the transition — container transforms included — in reverse under the predictive back gesture.
 *
 * - [targetState] is the *level* currently shown (a small key such as an enum or a username, not
 *   the whole UI state: content re-reads the live state, so data updates don't re-animate).
 * - [backTarget] is the level a back press goes to from [targetState], or null when back should
 *   not be handled here (it then falls through to the next handler, e.g. navigation).
 * - [onBack] performs the back (the screen's existing close action). It runs when the gesture
 *   commits, or immediately for a non-gesture back (button/keyboard); the transition then
 *   finishes from wherever the gesture left it. A cancelled gesture animates back to the start.
 *
 * Inside [content], [LocalContentAnimatedVisibilityScope] is this level's scope, for
 * `containerTransform(…, level = TransformLevel.Content)`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <S> PredictiveBackAnimatedContent(
    targetState: S,
    backTarget: S?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedContentScope.(S) -> Unit,
) {
    val seekable = remember { SeekableTransitionState(targetState) }
    val scope = rememberCoroutineScope()

    // Follow the real state: programmatic changes (row taps, the in-app back arrow) and the tail
    // of a committed back gesture both land here.
    LaunchedEffect(targetState) {
        if (seekable.currentState != targetState || seekable.targetState != targetState) {
            seekable.animateTo(targetState)
        }
    }

    PredictiveBackHandler(enabled = backTarget != null && backTarget != targetState) { progress ->
        val target = backTarget ?: return@PredictiveBackHandler
        try {
            progress.collect { event -> seekable.seekTo(event.progress, target) }
            onBack()
        } catch (e: CancellationException) {
            // Gesture abandoned: settle back on the level we never left.
            scope.launch { seekable.animateTo(seekable.currentState) }
            throw e
        }
    }

    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    rememberTransition(seekable).AnimatedContent(
        modifier = modifier,
        transitionSpec = {
            (fadeIn(effects) togetherWith fadeOut(effects)).using(SizeTransform(clip = false))
        },
    ) { level ->
        CompositionLocalProvider(LocalContentAnimatedVisibilityScope provides this) {
            content(level)
        }
    }
}
