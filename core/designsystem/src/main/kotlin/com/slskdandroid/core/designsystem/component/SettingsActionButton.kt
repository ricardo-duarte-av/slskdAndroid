package com.slskdandroid.core.designsystem.component

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.slskdandroid.core.designsystem.R

/**
 * Shared key for the gear ↔ Settings container transform: the gear button grows into the Settings
 * screen, and Settings shrinks back into the gear on back (predictive back included).
 */
const val SETTINGS_TRANSFORM_KEY = "settings-container"

/**
 * The shared "open Settings" action for top-level screens' app bars. Drop into a `TopAppBar`'s
 * `actions` slot so every section exposes Settings from its top-right corner consistently.
 */
@Composable
fun SettingsActionButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.containerTransform(SETTINGS_TRANSFORM_KEY, shape = CircleShape),
    ) {
        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.ds_settings))
    }
}
