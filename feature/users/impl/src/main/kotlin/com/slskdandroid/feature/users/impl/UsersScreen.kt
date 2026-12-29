package com.slskdandroid.feature.users.impl

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.slskdandroid.core.designsystem.component.PredictiveBackAnimatedContent
import com.slskdandroid.core.designsystem.component.SettingsActionButton
import com.slskdandroid.core.designsystem.component.containerTransform
import com.slskdandroid.core.designsystem.component.peerTransformKey
import com.slskdandroid.core.designsystem.component.asString
import com.slskdandroid.core.designsystem.testing.SlskdTestTags
import com.slskdandroid.core.model.UserPresence
import com.slskdandroid.core.model.UserProfile

@Composable
internal fun UsersRoute(
    onBrowseUser: (String) -> Unit,
    onChatUser: (String) -> Unit,
    onSettings: () -> Unit,
    viewModel: UsersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    UsersScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onBrowseUser = onBrowseUser,
        onChatUser = onChatUser,
        onSettings = onSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UsersScreen(
    uiState: UsersUiState,
    onAction: (UsersAction) -> Unit,
    onBrowseUser: (String) -> Unit,
    onChatUser: (String) -> Unit,
    onSettings: () -> Unit,
) {
    // The state of the level animating out (or that predictive back scrubs towards) is no longer
    // in uiState, so keep the last one of each level. Plain holders, not snapshot state.
    val lastIdle = remember { object { var value: UsersUiState.Idle = UsersUiState.Idle("") } }
    val lastUser = remember { object { var value: UsersUiState? = null } }
    if (uiState is UsersUiState.Idle) lastIdle.value = uiState else lastUser.value = uiState

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    // While a user is open/loading, back returns to the prompt rather than leaving the tab; the
    // predictive back gesture scrubs that transition.
    PredictiveBackAnimatedContent(
        targetState = uiState.username(),
        backTarget = if (uiState !is UsersUiState.Idle) UsersLevel(null) else null,
        onBack = { onAction(UsersAction.Close) },
    ) { level ->
        val shown: UsersUiState = when {
            level.username == null -> (uiState as? UsersUiState.Idle) ?: lastIdle.value
            uiState.username() == level -> uiState
            else -> lastUser.value?.takeIf { it.username() == level } ?: UsersUiState.Loading(checkNotNull(level.username))
        }
        UsersScaffold(shown, scrollBehavior, onAction, onBrowseUser, onChatUser, onSettings)
    }
}

/** The in-screen level: the username prompt (null) or one user's profile (incl. loading/error). */
private data class UsersLevel(val username: String?)

private fun UsersUiState.username(): UsersLevel = when (this) {
    is UsersUiState.Idle -> UsersLevel(null)
    is UsersUiState.Loading -> UsersLevel(username)
    is UsersUiState.Error -> UsersLevel(username)
    is UsersUiState.Loaded -> UsersLevel(profile.username)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UsersScaffold(
    uiState: UsersUiState,
    scrollBehavior: TopAppBarScrollBehavior,
    onAction: (UsersAction) -> Unit,
    onBrowseUser: (String) -> Unit,
    onChatUser: (String) -> Unit,
    onSettings: () -> Unit,
) {
    // A user's page is the container their row grew into (the peer "Info" action in Search,
    // Downloads, Uploads); back from the tab returns along the same transform.
    val username = uiState.username().username
    val container = if (username != null) Modifier.containerTransform(peerTransformKey(username)) else Modifier
    Scaffold(
        modifier = container.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { UsersTopBar(uiState, onAction, onSettings, scrollBehavior) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (uiState) {
                is UsersUiState.Idle -> IdlePrompt(uiState.query, onAction)

                is UsersUiState.Loading -> CenteredContent {
                    LoadingIndicator()
                    Text(
                        stringResource(R.string.users_loading, uiState.username),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }

                is UsersUiState.Error -> CenteredContent {
                    Text(
                        uiState.message.asString(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = { onAction(UsersAction.Retry) }) { Text(stringResource(R.string.users_retry)) }
                }

                is UsersUiState.Loaded -> UserProfileContent(
                    profile = uiState.profile,
                    onBrowse = { onBrowseUser(uiState.profile.username) },
                    onChat = { onChatUser(uiState.profile.username) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UsersTopBar(
    uiState: UsersUiState,
    onAction: (UsersAction) -> Unit,
    onSettings: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val title = when (uiState) {
        is UsersUiState.Idle -> stringResource(R.string.users_title)
        is UsersUiState.Loading -> uiState.username
        is UsersUiState.Error -> uiState.username
        is UsersUiState.Loaded -> uiState.profile.username
    }
    TopAppBar(
        title = { Text(title) },
        scrollBehavior = scrollBehavior,
        actions = {
            if (uiState !is UsersUiState.Idle) {
                IconButton(onClick = { onAction(UsersAction.Close) }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.users_close))
                }
            } else {
                SettingsActionButton(onSettings)
            }
        },
    )
}

@Composable
private fun IdlePrompt(query: String, onAction: (UsersAction) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { onAction(UsersAction.QueryChanged(it)) },
            label = { Text(stringResource(R.string.users_username_label)) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { onAction(UsersAction.Submit) }) {
                    Icon(Icons.Filled.Person, contentDescription = stringResource(R.string.users_lookup))
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onAction(UsersAction.Submit) }),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        CenteredMessage(stringResource(R.string.users_empty))
    }
}

@Composable
private fun UserProfileContent(
    profile: UserProfile,
    onBrowse: () -> Unit,
    onChat: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProfileHeader(profile)

        StatsCard(profile)

        // Arbitrary free text the peer wrote about themselves.
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.users_about),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    profile.description ?: stringResource(R.string.users_no_info),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (profile.description == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBrowse, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.users_browse))
            }
            OutlinedButton(onClick = onChat, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.users_chat))
            }
        }
    }
}

@Composable
private fun ProfileHeader(profile: UserProfile) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ProfilePicture(profile.pictureBase64)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(
                profile.username,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            PresenceLabel(profile.presence, profile.isPrivileged)
        }
    }
}

@Composable
private fun ProfilePicture(base64: String?) {
    val bitmap = remember(base64) { base64?.let(::decodeBase64Image) }
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.users_profile_picture),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PresenceLabel(presence: UserPresence, isPrivileged: Boolean) {
    val (text, color) = when (presence) {
        UserPresence.Online -> stringResource(R.string.users_presence_online) to MaterialTheme.colorScheme.primary
        UserPresence.Away -> stringResource(R.string.users_presence_away) to MaterialTheme.colorScheme.tertiary
        UserPresence.Offline -> stringResource(R.string.users_presence_offline) to MaterialTheme.colorScheme.onSurfaceVariant
        UserPresence.Unknown -> stringResource(R.string.users_presence_unknown) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape),
            content = { Surface(color = color, modifier = Modifier.fillMaxSize()) {} },
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
        if (isPrivileged) {
            Text(
                stringResource(R.string.users_privileged),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun StatsCard(profile: UserProfile) {
    ElevatedCard(modifier = Modifier.fillMaxWidth().testTag(SlskdTestTags.USER_STATS_CARD)) {
        Column(Modifier.padding(16.dp)) {
            StatRow(
                stringResource(R.string.users_stat_free_slot),
                stringResource(if (profile.hasFreeUploadSlot) R.string.users_yes else R.string.users_no),
            )
            StatDivider()
            StatRow(stringResource(R.string.users_stat_total_slots), profile.uploadSlots.toString())
            StatDivider()
            StatRow(stringResource(R.string.users_stat_queue_length), profile.queueLength.toString())
            StatDivider()
            StatRow(stringResource(R.string.users_stat_ip), profile.ipAddress ?: stringResource(R.string.users_unknown))
            StatDivider()
            StatRow(stringResource(R.string.users_stat_port), profile.port?.toString() ?: stringResource(R.string.users_unknown))
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun StatDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun CenteredMessage(
    message: String,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun CenteredContent(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }
}

/** Decodes a base64 profile picture; returns null if the payload isn't a valid image. */
private fun decodeBase64Image(base64: String): android.graphics.Bitmap? = runCatching {
    val bytes = Base64.decode(base64, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
