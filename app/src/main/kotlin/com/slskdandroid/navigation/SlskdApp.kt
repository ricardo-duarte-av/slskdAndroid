package com.slskdandroid.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.slskdandroid.core.designsystem.component.LocalSharedTransitionScope
import com.slskdandroid.feature.browse.api.BROWSE_USER_ROUTE
import com.slskdandroid.feature.browse.api.browseUserRoute
import com.slskdandroid.feature.browse.impl.browseScreen
import com.slskdandroid.feature.chat.api.CHAT_USER_ROUTE
import com.slskdandroid.feature.chat.api.chatUserRoute
import com.slskdandroid.feature.chat.impl.chatScreen
import com.slskdandroid.feature.downloads.impl.downloadsScreen
import com.slskdandroid.feature.rooms.impl.roomsScreen
import com.slskdandroid.feature.search.api.SEARCH_DETAIL_ROUTE
import com.slskdandroid.feature.search.api.SEARCH_ROUTE
import com.slskdandroid.feature.search.api.searchDetailRoute
import com.slskdandroid.feature.search.impl.searchDetailScreen
import com.slskdandroid.feature.search.impl.searchListScreen
import com.slskdandroid.feature.settings.api.SETTINGS_ROUTE
import com.slskdandroid.feature.settings.impl.settingsScreen
import com.slskdandroid.feature.uploads.impl.uploadsScreen
import com.slskdandroid.feature.users.api.USERS_USER_ROUTE
import com.slskdandroid.feature.users.api.usersUserRoute
import com.slskdandroid.feature.users.impl.usersScreen

/**
 * The signed-in app shell: an adaptive navigation suite (bottom bar on compact, rail on
 * medium, drawer on expanded) over a NavHost of the top-level destinations.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SlskdApp(
    navController: NavHostController = rememberNavController(),
) {
    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    val motion = MaterialTheme.motionScheme

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { destination ->
                // Match by the leading route segment so nested routes (e.g. "search/{id}")
                // keep their top-level tab highlighted.
                val selected = currentDestination?.hierarchy?.any {
                    it.route?.substringBefore('/') == destination.route
                } == true
                item(
                    selected = selected,
                    onClick = { navController.navigateToTopLevel(destination) },
                    // Icons only — no text label. contentDescription keeps it accessible.
                    icon = {
                        Icon(
                            destination.icon,
                            contentDescription = stringResource(destination.labelRes),
                        )
                    },
                )
            }
        },
    ) {
        // One SharedTransitionLayout over every destination, so container transforms (gear →
        // Settings, search row → results, peer row → Users/Browse/Chat) can morph across them.
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavHost(
                    navController = navController,
                    startDestination = TopLevelDestination.SEARCH.route,
                    // Container-transform pairs: the shared container (see `containerTransform`) owns the
                    // motion, so the rest of each screen only cross-fades. Everything else — moving between
                    // the sections — is Material's fade-through for peer destinations. Back (button or
                    // predictive gesture) seeks these same transitions, so it runs the transform/fade-through
                    // in reverse rather than a generic slide.
                    enterTransition = {
                        if (isContainerTransform(initialState.route(), targetState.route())) {
                            fadeIn(motion.defaultEffectsSpec())
                        } else {
                            fadeThroughIn(motion)
                        }
                    },
                    exitTransition = {
                        if (isContainerTransform(initialState.route(), targetState.route())) {
                            fadeOut(motion.defaultEffectsSpec())
                        } else {
                            fadeThroughOut(motion)
                        }
                    },
                    popEnterTransition = {
                        if (isContainerTransform(initialState.route(), targetState.route())) {
                            fadeIn(motion.defaultEffectsSpec())
                        } else {
                            fadeThroughIn(motion)
                        }
                    },
                    popExitTransition = {
                        if (isContainerTransform(initialState.route(), targetState.route())) {
                            fadeOut(motion.defaultEffectsSpec())
                        } else {
                            fadeThroughOut(motion)
                        }
                    },
                ) {
                    // Cross-tab jumps (open a peer in the Browse / Users tab). Switch tabs the same way
                    // the nav suite does — pop to the start destination saving the current tab's state —
                    // so the originating tab is restored via its nav item rather than left nested under
                    // the target (which previously stranded the user when they closed the peer).
                    val onBrowseUser: (String) -> Unit = { user ->
                        navController.navigate(browseUserRoute(user)) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                    val onUserInfo: (String) -> Unit = { user ->
                        navController.navigate(usersUserRoute(user)) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                    // Open the Chat tab pre-targeted at a peer (lands on the new-message composer).
                    val onChatUser: (String) -> Unit = { user ->
                        navController.navigate(chatUserRoute(user)) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                    // Settings is reachable from every top-level screen's top bar. Keep it off the nav
                    // suite (it's not a section) but on the back stack so it pops back to the origin tab.
                    val onSettings: () -> Unit = {
                        navController.navigate(SETTINGS_ROUTE) { launchSingleTop = true }
                    }
                    searchListScreen(
                        onOpenSearch = { id -> navController.navigate(searchDetailRoute(id)) },
                        onSettings = onSettings,
                    )
                    searchDetailScreen(
                        onBack = { navController.popBackStack() },
                        onBrowseUser = onBrowseUser,
                        onUserInfo = onUserInfo,
                        onChatUser = onChatUser,
                    )
                    downloadsScreen(onBrowseUser = onBrowseUser, onUserInfo = onUserInfo, onChatUser = onChatUser, onSettings = onSettings)
                    uploadsScreen(onBrowseUser = onBrowseUser, onUserInfo = onUserInfo, onChatUser = onChatUser, onSettings = onSettings)
                    roomsScreen(onUserInfo = onUserInfo, onSettings = onSettings)
                    chatScreen(onSettings = onSettings)
                    usersScreen(
                        onBrowseUser = onBrowseUser,
                        onChatUser = onChatUser,
                        onSettings = onSettings,
                    )
                    browseScreen(onSettings = onSettings)
                    settingsScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        // Single-top, and pop back to the start destination so the back stack doesn't grow
        // as the user hops between tabs (standard bottom-nav behaviour).
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavBackStackEntry.route(): String? = destination.route

/**
 * Whether moving between [from] and [to] (either direction) is a container transform, i.e. a
 * screen whose root shares a `containerTransform` key with an element of the other screen:
 * - any screen ↔ Settings (the top-bar gear),
 * - the search list ↔ a search's results (the list row),
 * - any screen → a peer's Users / Browse / Chat page (the peer's row in Search, Downloads, Uploads).
 * When the source element isn't on screen, the shared container has no partner and this degrades
 * to a plain cross-fade.
 */
internal fun isContainerTransform(from: String?, to: String?): Boolean {
    if (from == null || to == null) return false
    if (from == SETTINGS_ROUTE || to == SETTINGS_ROUTE) return true
    if (setOf(from, to) == setOf(SEARCH_ROUTE, SEARCH_DETAIL_ROUTE)) return true
    return to in PEER_ROUTES || from in PEER_ROUTES
}

private val PEER_ROUTES = setOf(USERS_USER_ROUTE, BROWSE_USER_ROUTE, CHAT_USER_ROUTE)

/**
 * Material fade-through, incoming half: fades in while settling up from 92% scale. Effects use
 * the theme's expressive effects spring, the scale its spatial spring.
 */
private fun fadeThroughIn(motion: MotionScheme): EnterTransition =
    fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = FADE_THROUGH_SCALE)

/** Material fade-through, outgoing half: a quick fade, so the incoming screen reads as replacing it. */
private fun fadeThroughOut(motion: MotionScheme): ExitTransition = fadeOut(motion.fastEffectsSpec())

private const val FADE_THROUGH_SCALE = 0.92f
