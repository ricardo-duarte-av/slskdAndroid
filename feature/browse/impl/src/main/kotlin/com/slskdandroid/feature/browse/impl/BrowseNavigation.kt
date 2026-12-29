package com.slskdandroid.feature.browse.impl

import com.slskdandroid.core.designsystem.component.ProvideNavAnimatedVisibilityScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.slskdandroid.feature.browse.api.BROWSE_ROUTE
import com.slskdandroid.feature.browse.api.BROWSE_USER_ARG
import com.slskdandroid.feature.browse.api.BROWSE_USER_ROUTE

/**
 * Wires the Browse routes into an app-level [NavGraphBuilder]: the typed-username landing and the
 * peer deep-link (`browse/{username}`) opened from Search/Downloads/Uploads.
 */
fun NavGraphBuilder.browseScreen(onSettings: () -> Unit) {
    composable(route = BROWSE_ROUTE) {
        ProvideNavAnimatedVisibilityScope(this) {
            BrowseRoute(onSettings = onSettings)
        }
    }
    composable(
        route = BROWSE_USER_ROUTE,
        arguments = listOf(navArgument(BROWSE_USER_ARG) { type = NavType.StringType }),
    ) {
        ProvideNavAnimatedVisibilityScope(this) {
            BrowseRoute(onSettings = onSettings)
        }
    }
}
