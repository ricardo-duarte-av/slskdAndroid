package com.slskdandroid.feature.downloads.impl

import com.slskdandroid.core.designsystem.component.ProvideNavAnimatedVisibilityScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.slskdandroid.feature.downloads.api.DOWNLOADS_ROUTE

/** Wires the Downloads route into an app-level [NavGraphBuilder]. */
fun NavGraphBuilder.downloadsScreen(
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
    onSettings: () -> Unit,
) {
    composable(route = DOWNLOADS_ROUTE) {
        ProvideNavAnimatedVisibilityScope(this) {
            DownloadsRoute(
                onBrowseUser = onBrowseUser,
                onUserInfo = onUserInfo,
                onChatUser = onChatUser,
                onSettings = onSettings,
            )
        }
    }
}
