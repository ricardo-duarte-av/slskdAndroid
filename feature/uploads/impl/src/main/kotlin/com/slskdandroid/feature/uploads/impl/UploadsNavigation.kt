package com.slskdandroid.feature.uploads.impl

import com.slskdandroid.core.designsystem.component.ProvideNavAnimatedVisibilityScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.slskdandroid.feature.uploads.api.UPLOADS_ROUTE

/** Wires the Uploads route into an app-level [NavGraphBuilder]. */
fun NavGraphBuilder.uploadsScreen(
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
    onSettings: () -> Unit,
) {
    composable(route = UPLOADS_ROUTE) {
        ProvideNavAnimatedVisibilityScope(this) {
            UploadsRoute(
                onBrowseUser = onBrowseUser,
                onUserInfo = onUserInfo,
                onChatUser = onChatUser,
                onSettings = onSettings,
            )
        }
    }
}
