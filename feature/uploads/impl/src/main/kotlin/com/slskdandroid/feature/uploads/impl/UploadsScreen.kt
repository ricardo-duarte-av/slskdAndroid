package com.slskdandroid.feature.uploads.impl

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.slskdandroid.core.designsystem.component.CenteredLoading
import com.slskdandroid.core.designsystem.component.ExpandChevron
import com.slskdandroid.core.designsystem.component.GroupRowKind
import com.slskdandroid.core.designsystem.component.ReadableWidth
import com.slskdandroid.core.designsystem.component.SelectionToolbar
import com.slskdandroid.core.designsystem.component.SelectionToolbarClearance
import com.slskdandroid.core.designsystem.component.SettingsActionButton
import com.slskdandroid.core.designsystem.component.TransferItem
import com.slskdandroid.core.designsystem.component.TransferPhase
import com.slskdandroid.core.designsystem.component.TransferStatusLine
import com.slskdandroid.core.designsystem.component.asString
import com.slskdandroid.core.designsystem.component.containerTransform
import com.slskdandroid.core.designsystem.component.flattenGroups
import com.slskdandroid.core.designsystem.component.formatBytes
import com.slskdandroid.core.designsystem.component.peerTransformKey
import com.slskdandroid.core.designsystem.component.resultGroupColors
import com.slskdandroid.core.designsystem.component.resultGroupRowPadding
import com.slskdandroid.core.designsystem.component.resultGroupShapes
import com.slskdandroid.core.designsystem.component.transferStatusOf
import com.slskdandroid.core.designsystem.testing.SlskdTestTags
import com.slskdandroid.core.model.Upload
import com.slskdandroid.core.model.UploadState
import kotlinx.coroutines.flow.Flow

@Composable
internal fun UploadsRoute(
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
    onSettings: () -> Unit,
    viewModel: UploadsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    BulkActionFeedback(viewModel.events, snackbarHostState)

    UploadsScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onBrowseUser = onBrowseUser,
        onUserInfo = onUserInfo,
        onChatUser = onChatUser,
        onSettings = onSettings,
        snackbarHostState = snackbarHostState,
    )
}

/** Turns one-shot [UploadsEvent]s into snackbars. No Undo — see [UploadsEvent]. */
@Composable
private fun BulkActionFeedback(events: Flow<UploadsEvent>, snackbarHostState: SnackbarHostState) {
    val resources = LocalContext.current.resources
    LaunchedEffect(events) {
        events.collect { event ->
            val message = when (event) {
                is UploadsEvent.Removed ->
                    resources.getQuantityString(R.plurals.uploads_removed, event.count, event.count)

                is UploadsEvent.Cancelled ->
                    resources.getQuantityString(R.plurals.uploads_cancelled, event.count, event.count)

                is UploadsEvent.Failed ->
                    resources.getString(R.string.uploads_action_failed, event.failed, event.attempted)
            }
            snackbarHostState.showSnackbar(message = message, withDismissAction = true)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UploadsScreen(
    uiState: UploadsUiState,
    onAction: (UploadsAction) -> Unit,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
    onSettings: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    // While selecting, system back clears the selection rather than leaving the screen.
    BackHandler(enabled = uiState.inSelectionMode) { onAction(UploadsAction.ClearSelection) }

    // M3 expects a scroll behaviour on app bars over scrolling content; without one the
    // bar is a static block that never yields vertical space.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.uploads_title)) },
                actions = { SettingsActionButton(onSettings) },
                scrollBehavior = scrollBehavior,
            )
        },
        // Hidden until something is selected, then springs in as an Expressive floating toolbar.
        // Remove covers every state: with remove=true it cancels active transfers too.
        floatingActionButton = {
            SelectionToolbar(
                visible = uiState.inSelectionMode,
                summary = stringResource(R.string.uploads_selected_count, uiState.selectedIds.size),
                clearLabel = stringResource(R.string.uploads_clear),
                onClear = { onAction(UploadsAction.ClearSelection) },
                primaryIcon = Icons.Filled.Delete,
                primaryLabel = stringResource(R.string.uploads_remove),
                onPrimary = { onAction(UploadsAction.RemoveSelected) },
            )
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            BulkActionBar(onAction)

            when (uiState.loadState) {
                LoadState.Loading -> CenteredLoading(stringResource(R.string.uploads_loading))

                is LoadState.Error ->
                    CenteredMessage(uiState.loadState.message.asString(), MaterialTheme.colorScheme.error)

                LoadState.Loaded ->
                    if (uiState.users.isEmpty()) {
                        CenteredMessage(stringResource(R.string.uploads_empty))
                    } else {
                        UploadsList(uiState, onAction, onBrowseUser, onUserInfo, onChatUser)
                    }
            }
        }
    }
}

@Composable
private fun BulkActionBar(onAction: (UploadsAction) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MenuButton(
            label = stringResource(R.string.uploads_bulk_cancel),
            options = listOf(
                stringResource(R.string.uploads_filter_all) to CancelFilter.All,
                stringResource(R.string.uploads_filter_queued) to CancelFilter.Queued,
                stringResource(R.string.uploads_filter_in_progress) to CancelFilter.InProgress,
            ),
            onSelect = { onAction(UploadsAction.BulkCancel(it)) },
            modifier = Modifier.weight(1f),
        )
        MenuButton(
            label = stringResource(R.string.uploads_bulk_remove_all),
            options = listOf(
                stringResource(R.string.uploads_filter_succeeded) to RemoveFilter.Succeeded,
                stringResource(R.string.uploads_filter_errored) to RemoveFilter.Errored,
                stringResource(R.string.uploads_filter_cancelled) to RemoveFilter.Cancelled,
                stringResource(R.string.uploads_filter_all_completed) to RemoveFilter.Completed,
            ),
            onSelect = { onAction(UploadsAction.BulkRemove(it)) },
            modifier = Modifier.weight(1f),
        )
    }
}

/** A bulk action as a chip that opens its filter menu (which transfers to retry/cancel/remove). */
@Composable
private fun <T> MenuButton(
    label: String,
    options: List<Pair<String, T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        AssistChip(
            onClick = { expanded = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (text, value) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UploadsList(
    uiState: UploadsUiState,
    onAction: (UploadsAction) -> Unit,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
) {
    // Peer → folder → transfer as one connected (segmented) group per peer, matching Search and
    // Downloads. Every visible row is its own lazy item, so collapse/expand animates per row.
    val rows = remember(uiState.users, uiState.collapsedUsers, uiState.collapsedDirectories) {
        flattenGroups(
            peers = uiState.users,
            peerKey = { "user-${it.username}" },
            peerExpanded = { it.username !in uiState.collapsedUsers },
            folders = { it.directories },
            folderKey = { user, dir -> "dir-${user.username}-${dir.directory}" },
            folderExpanded = { user, dir -> directoryKey(user.username, dir.directory) !in uiState.collapsedDirectories },
            files = { it.uploads },
            fileKey = { _, _, upload -> "upload-${upload.id}" },
        )
    }
    ReadableWidth {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = if (uiState.inSelectionMode) SelectionToolbarClearance else 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            items(rows, key = { it.key }, contentType = { it.kind }) { row ->
                val modifier = Modifier
                    .animateItem()
                    .resultGroupRowPadding(row)
                    .fillMaxWidth()
                when (row.kind) {
                    GroupRowKind.Peer -> PeerHeader(
                        user = row.peer,
                        collapsed = row.peer.username in uiState.collapsedUsers,
                        index = row.index,
                        count = row.count,
                        onToggle = { onAction(UploadsAction.ToggleCollapse(row.peer.username)) },
                        onBrowseUser = onBrowseUser,
                        onUserInfo = onUserInfo,
                        onChatUser = onChatUser,
                        modifier = modifier.testTag(SlskdTestTags.TRANSFER_USER_CARD),
                    )

                    GroupRowKind.Folder -> {
                        val dir = checkNotNull(row.folder)
                        DirectoryHeader(
                            dir = dir,
                            collapsed = directoryKey(row.peer.username, dir.directory) in uiState.collapsedDirectories,
                            index = row.index,
                            count = row.count,
                            onToggle = {
                                onAction(UploadsAction.ToggleDirectoryCollapse(row.peer.username, dir.directory))
                            },
                            modifier = modifier,
                        )
                    }

                    GroupRowKind.File -> {
                        val upload = checkNotNull(row.file)
                        UploadRow(
                            upload = upload,
                            selected = upload.id in uiState.selectedIds,
                            inSelectionMode = uiState.inSelectionMode,
                            index = row.index,
                            count = row.count,
                            onAction = onAction,
                            modifier = modifier,
                        )
                    }
                }
            }
        }
    }
}

/** A peer's header: the first segment of its group, with the peer's aggregate transfer status. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeerHeader(
    user: UserUploads,
    collapsed: Boolean,
    index: Int,
    count: Int,
    onToggle: () -> Unit,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shapes = resultGroupShapes(index, count)
    SegmentedListItem(
        onClick = onToggle,
        shapes = shapes,
        colors = resultGroupColors(GroupRowKind.Peer),
        // The header is what grows into the peer's Users / Browse / Chat page.
        modifier = modifier.containerTransform(peerTransformKey(user.username), shape = shapes.shape),
        leadingContent = {
            ExpandChevron(
                expanded = !collapsed,
                contentDescription = stringResource(
                    if (collapsed) R.string.uploads_expand_user else R.string.uploads_collapse_user,
                    user.username,
                ),
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        trailingContent = { PeerOverflowMenu(user.username, onBrowseUser, onUserInfo, onChatUser) },
        supportingContent = {
            TransferStatusLine(
                status = transferStatusOf(user.directories.flatMap { it.uploads }.map { it.toTransferItem() }),
                modifier = Modifier.padding(top = 4.dp),
            )
        },
    ) {
        Text(
            stringResource(
                R.string.uploads_peer_summary,
                user.username,
                pluralStringResource(R.plurals.uploads_peer_files, user.fileCount, user.fileCount),
            ),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Per-peer overflow actions: open the peer's profile, browse their share, or message them. */
@Composable
private fun PeerOverflowMenu(
    username: String,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.uploads_more_actions_for, username),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.uploads_info)) },
                onClick = {
                    expanded = false
                    onUserInfo(username)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.uploads_browse_user)) },
                onClick = {
                    expanded = false
                    onBrowseUser(username)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.uploads_chat)) },
                onClick = {
                    expanded = false
                    onChatUser(username)
                },
            )
        }
    }
}

/** A folder: an in-group sub-header with the folder's aggregate status. Tap collapses its files. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DirectoryHeader(
    dir: DirectoryUploads,
    collapsed: Boolean,
    index: Int,
    count: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        onClick = onToggle,
        shapes = resultGroupShapes(index, count),
        colors = resultGroupColors(GroupRowKind.Folder),
        modifier = modifier,
        leadingContent = {
            ExpandChevron(
                expanded = !collapsed,
                contentDescription = stringResource(
                    if (collapsed) R.string.uploads_expand_directory else R.string.uploads_collapse_directory,
                ),
                modifier = Modifier.size(20.dp),
            )
        },
        supportingContent = {
            TransferStatusLine(
                status = transferStatusOf(dir.uploads.map { it.toTransferItem() }),
                modifier = Modifier.padding(top = 4.dp),
            )
        },
    ) {
        // No ellipsis: the full remote path scrolls horizontally so long paths stay readable.
        Text(
            dir.directory.ifBlank { "(root)" },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

/**
 * A transfer: a selectable segment. Long-press (or the TalkBack action) enters multi-select; in
 * selection mode a tap toggles it, and selection morphs/tints the segment.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UploadRow(
    upload: Upload,
    selected: Boolean,
    inSelectionMode: Boolean,
    index: Int,
    count: Int,
    onAction: (UploadsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectLabel = stringResource(R.string.uploads_select_transfer)
    val toggleLabel = stringResource(R.string.uploads_toggle_selection)
    SegmentedListItem(
        selected = selected,
        onClick = { if (inSelectionMode) onAction(UploadsAction.ToggleSelection(upload.id)) },
        onLongClick = { onAction(UploadsAction.StartSelection(upload.id)) },
        onLongClickLabel = selectLabel,
        shapes = resultGroupShapes(index, count),
        colors = resultGroupColors(GroupRowKind.File),
        // Selection mode is otherwise only reachable by long-press; name it as an action so
        // TalkBack can offer it from the actions menu (and name the tap while selecting).
        modifier = modifier.semantics {
            customActions = buildList {
                add(CustomAccessibilityAction(selectLabel) { onAction(UploadsAction.StartSelection(upload.id)); true })
                if (inSelectionMode) {
                    add(CustomAccessibilityAction(toggleLabel) { onAction(UploadsAction.ToggleSelection(upload.id)); true })
                }
            }
        },
        leadingContent = if (inSelectionMode) {
            {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onAction(UploadsAction.ToggleSelection(upload.id)) },
                )
            }
        } else {
            null
        },
        supportingContent = {
            Column {
                Text(
                    upload.statusLine(),
                    style = MaterialTheme.typography.labelSmall,
                    color = stateColor(upload.state),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (upload.state == UploadState.InProgress) {
                    Spacer(Modifier.height(6.dp))
                    LinearWavyProgressIndicator(
                        progress = { (upload.percentComplete / 100.0).toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                }
            }
        },
    ) {
        Text(
            upload.displayName,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun stateColor(state: UploadState): Color = when (state) {
    UploadState.InProgress -> MaterialTheme.colorScheme.primary
    UploadState.Completed -> MaterialTheme.colorScheme.primary
    UploadState.Queued -> MaterialTheme.colorScheme.tertiary
    UploadState.Failed -> MaterialTheme.colorScheme.error
    UploadState.Unknown -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun Upload.toTransferItem(): TransferItem = TransferItem(state.toTransferPhase(), percentComplete)

private fun UploadState.toTransferPhase(): TransferPhase = when (this) {
    UploadState.Queued -> TransferPhase.Queued
    UploadState.InProgress -> TransferPhase.InProgress
    UploadState.Completed -> TransferPhase.Completed
    UploadState.Failed -> TransferPhase.Failed
    UploadState.Unknown -> TransferPhase.Unknown
}

/** A compact, state-appropriate one-liner: state + size/progress/speed/queue position. */
@Composable
private fun Upload.statusLine(): String = when (state) {
    UploadState.InProgress ->
        if (averageSpeed > 0) {
            stringResource(
                R.string.uploads_status_in_progress_speed,
                formatBytes(bytesTransferred),
                formatBytes(sizeBytes),
                formatBytes(averageSpeed.toLong()),
            )
        } else {
            stringResource(
                R.string.uploads_status_in_progress,
                formatBytes(bytesTransferred),
                formatBytes(sizeBytes),
            )
        }

    UploadState.Queued -> placeInQueue
        ?.let { stringResource(R.string.uploads_status_queued_position, it) }
        ?: stringResource(R.string.uploads_status_queued, formatBytes(sizeBytes))

    UploadState.Completed -> stringResource(R.string.uploads_status_sent, formatBytes(sizeBytes))

    UploadState.Failed -> exception?.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.uploads_status_failed_reason, formatBytes(sizeBytes), it) }
        ?: stringResource(R.string.uploads_status_failed, formatBytes(sizeBytes))

    UploadState.Unknown -> formatBytes(sizeBytes)
}



