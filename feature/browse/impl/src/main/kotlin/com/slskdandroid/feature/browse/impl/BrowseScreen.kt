package com.slskdandroid.feature.browse.impl

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.slskdandroid.core.designsystem.component.PredictiveBackAnimatedContent
import com.slskdandroid.core.designsystem.component.ReadableWidth
import com.slskdandroid.core.designsystem.component.SelectionToolbar
import com.slskdandroid.core.designsystem.component.SelectionToolbarClearance
import com.slskdandroid.core.designsystem.component.TransformLevel
import com.slskdandroid.core.designsystem.component.containerTransform
import com.slskdandroid.core.designsystem.component.peerTransformKey
import com.slskdandroid.core.designsystem.component.SettingsActionButton
import com.slskdandroid.core.designsystem.component.formatBytes
import com.slskdandroid.core.designsystem.component.asString
import com.slskdandroid.core.designsystem.testing.SlskdTestTags

@Composable
internal fun BrowseRoute(
    onSettings: () -> Unit,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BrowseScreen(uiState = uiState, onAction = viewModel::onAction, onSettings = onSettings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowseScreen(
    uiState: BrowseUiState,
    onAction: (BrowseAction) -> Unit,
    onSettings: () -> Unit,
) {
    val phase = uiState.phase
    // Phases that are animating out (or that predictive back scrubs towards) are no longer in
    // uiState, so keep the last one of each level. Plain holders, not snapshot state: only
    // written here and read by the same pass.
    val lastUserPhase = remember { object { var value: BrowsePhase? = null } }
    val lastFiles = remember { object { var value: BrowsePhase.Files? = null } }
    when (phase) {
        is BrowsePhase.Files -> lastFiles.value = phase
        BrowsePhase.Idle -> Unit
        else -> lastUserPhase.value = phase
    }

    // One behaviour across all phase-specific bars, so the collapse state survives moving
    // between the tree and a folder's file list.
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    // Back: from a file list return to the tree; while browsing a user, close that user. Each is
    // the reverse of how it opened — the folder's tree row grows into its file list — and the
    // predictive back gesture scrubs it.
    PredictiveBackAnimatedContent(
        targetState = phase.level(),
        backTarget = when (phase) {
            is BrowsePhase.Files -> BrowseLevel.User(phase.username)
            is BrowsePhase.Tree, is BrowsePhase.Loading, is BrowsePhase.Error -> BrowseLevel.Idle
            BrowsePhase.Idle -> null
        },
        onBack = {
            if (phase is BrowsePhase.Files) onAction(BrowseAction.CloseDirectory) else onAction(BrowseAction.CloseUser)
        },
    ) { level ->
        val shown: BrowsePhase = when (level) {
            BrowseLevel.Idle -> BrowsePhase.Idle
            is BrowseLevel.User -> phase.takeIf { it.level() == level }
                ?: lastUserPhase.value?.takeIf { it.level() == level }
                ?: BrowsePhase.Loading(level.username, null)
            is BrowseLevel.Files -> (phase as? BrowsePhase.Files)?.takeIf { it.level() == level }
                ?: lastFiles.value?.takeIf { it.level() == level }
                ?: phase
        }
        PhaseScaffold(shown, uiState, scrollBehavior, onAction, onSettings)
    }
}

/** The in-screen levels: the username prompt, a user's tree (incl. loading/error), a folder's files. */
private sealed interface BrowseLevel {
    data object Idle : BrowseLevel
    data class User(val username: String) : BrowseLevel
    data class Files(val username: String, val directory: String) : BrowseLevel
}

private fun BrowsePhase.level(): BrowseLevel = when (this) {
    BrowsePhase.Idle -> BrowseLevel.Idle
    is BrowsePhase.Loading -> BrowseLevel.User(username)
    is BrowsePhase.Error -> BrowseLevel.User(username)
    is BrowsePhase.Tree -> BrowseLevel.User(username)
    is BrowsePhase.Files -> BrowseLevel.Files(username, directory)
}

/** Container-transform key shared by a folder's tree row and its file list. */
private fun folderKey(path: String) = "browse-dir-$path"

private fun BrowsePhase.username(): String? = when (this) {
    BrowsePhase.Idle -> null
    is BrowsePhase.Loading -> username
    is BrowsePhase.Error -> username
    is BrowsePhase.Tree -> username
    is BrowsePhase.Files -> username
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PhaseScaffold(
    phase: BrowsePhase,
    uiState: BrowseUiState,
    scrollBehavior: TopAppBarScrollBehavior,
    onAction: (BrowseAction) -> Unit,
    onSettings: () -> Unit,
) {
    val selecting = phase is BrowsePhase.Files && uiState.selectedCount > 0
    val container = when (phase) {
        // A folder's file list is the container its tree row grew into.
        is BrowsePhase.Files -> Modifier.containerTransform(folderKey(phase.directory), level = TransformLevel.Content)
        // A user's share is the container their row grew into (peer "Browse" action elsewhere).
        BrowsePhase.Idle -> Modifier
        else -> Modifier.containerTransform(peerTransformKey(checkNotNull(phase.username())))
    }
    Scaffold(
        modifier = container.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { BrowseTopBar(phase, onAction, onSettings, scrollBehavior) },
        // Multi-select actions float over the file list (Expressive floating toolbar).
        floatingActionButton = {
            SelectionToolbar(
                visible = selecting,
                summary = stringResource(
                    R.string.browse_selection_summary,
                    pluralStringResource(R.plurals.browse_selected_files, uiState.selectedCount, uiState.selectedCount),
                    formatBytes(uiState.selectedSizeBytes),
                ),
                clearLabel = stringResource(R.string.browse_clear),
                onClear = { onAction(BrowseAction.ClearSelection) },
                primaryIcon = Icons.Filled.Download,
                primaryLabel = stringResource(R.string.browse_download_selected),
                onPrimary = { onAction(BrowseAction.DownloadSelected) },
            )
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (phase) {
                BrowsePhase.Idle -> IdlePrompt(uiState.query, onAction)

                is BrowsePhase.Loading -> CenteredContent {
                    val percent = phase.percent
                    if (percent == null) {
                        LoadingIndicator()
                        Text(
                            stringResource(R.string.browse_loading, phase.username),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        LoadingIndicator(progress = { percent / 100f })
                        Text(
                            stringResource(R.string.browse_loading_percent, phase.username, percent),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                is BrowsePhase.Error ->
                    CenteredMessage(phase.message.asString(), MaterialTheme.colorScheme.error)

                is BrowsePhase.Tree -> Column(Modifier.fillMaxSize()) {
                    FilterField(phase.filter, stringResource(R.string.browse_filter_folders)) {
                        onAction(BrowseAction.SetTreeFilter(it))
                    }
                    if (phase.rows.isEmpty()) {
                        CenteredMessage(
                            if (phase.filter.isBlank()) {
                                stringResource(R.string.browse_nothing_shared, phase.username)
                            } else {
                                stringResource(R.string.browse_no_folders_match, phase.filter)
                            },
                        )
                    } else {
                        DirectoryTree(phase.rows, onAction)
                    }
                }

                is BrowsePhase.Files -> Column(Modifier.fillMaxSize()) {
                    FilterField(phase.filter, stringResource(R.string.browse_filter_files)) {
                        onAction(BrowseAction.SetFileFilter(it))
                    }
                    FileList(phase, selecting, onAction)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowseTopBar(
    phase: BrowsePhase,
    onAction: (BrowseAction) -> Unit,
    onSettings: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val closeAction: @Composable () -> Unit = {
        IconButton(onClick = { onAction(BrowseAction.CloseUser) }) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.browse_close_user))
        }
    }
    when (phase) {
        BrowsePhase.Idle -> TopAppBar(
            title = { Text(stringResource(R.string.browse_title)) },
            actions = { SettingsActionButton(onSettings) },
            scrollBehavior = scrollBehavior,
        )

        is BrowsePhase.Loading -> TopAppBar(
            title = { Text(phase.username) },
            actions = { closeAction() },
            scrollBehavior = scrollBehavior,
        )

        is BrowsePhase.Error -> TopAppBar(
            title = { Text(phase.username) },
            actions = { closeAction() },
            scrollBehavior = scrollBehavior,
        )

        is BrowsePhase.Tree -> TopAppBar(
            title = { Text(phase.username) },
            actions = { closeAction() },
            scrollBehavior = scrollBehavior,
        )

        is BrowsePhase.Files -> TopAppBar(
            scrollBehavior = scrollBehavior,
            navigationIcon = {
                IconButton(onClick = { onAction(BrowseAction.CloseDirectory) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.browse_back_to_folders))
                }
            },
            title = {
                Text(baseName(phase.directory), maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            actions = { closeAction() },
        )
    }
}

@Composable
private fun IdlePrompt(query: String, onAction: (BrowseAction) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = { onAction(BrowseAction.QueryChanged(it)) },
        label = { Text(stringResource(R.string.browse_username_label)) },
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = { onAction(BrowseAction.Submit) }) {
                Icon(Icons.Filled.Folder, contentDescription = stringResource(R.string.browse_action))
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onAction(BrowseAction.Submit) }),
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    )
    CenteredMessage(stringResource(R.string.browse_empty))
}

@Composable
private fun FilterField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.browse_clear_filter))
                }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun DirectoryTree(rows: List<TreeRow>, onAction: (BrowseAction) -> Unit) {
    ReadableWidth {
    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(rows, key = { it.path }) { row ->
                TreeNodeRow(row, onAction, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun TreeNodeRow(
    row: TreeRow,
    onAction: (BrowseAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    // A folder that opens a file list is the container that grows into it.
    val opensFiles = row.exactPath != null && row.fileCount > 0
    Row(
        modifier = modifier
            .then(
                if (opensFiles) {
                    Modifier.containerTransform(folderKey(checkNotNull(row.exactPath)), level = TransformLevel.Content)
                } else {
                    Modifier
                },
            )
            .fillMaxWidth()
            .testTag(SlskdTestTags.BROWSE_TREE_ROW)
            .clickable {
                // Tapping a folder with files opens it; otherwise it expands/collapses.
                val exactPath = row.exactPath
                if (exactPath != null && row.fileCount > 0) {
                    onAction(BrowseAction.OpenDirectory(exactPath))
                } else if (row.hasChildren) {
                    onAction(BrowseAction.ToggleExpand(row.path))
                }
            }
            .padding(
                start = (12 + row.depth * 16).dp,
                end = 12.dp,
                top = 10.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.hasChildren) {
            IconButton(
                onClick = { onAction(BrowseAction.ToggleExpand(row.path)) },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = if (row.expanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(
                        if (row.expanded) R.string.browse_collapse else R.string.browse_expand,
                    ),
                )
            }
        } else {
            Icon(
                Icons.Filled.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            row.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (row.fileCount > 0) {
            Text(
                "${row.fileCount} files",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun FileList(phase: BrowsePhase.Files, selecting: Boolean, onAction: (BrowseAction) -> Unit) {
    ReadableWidth {
    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = if (selecting) SelectionToolbarClearance else 16.dp),
        ) {
            item(key = "path-header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TriStateCheckbox(
                        state = when (phase.selection) {
                            TriState.None -> ToggleableState.Off
                            TriState.Some -> ToggleableState.Indeterminate
                            TriState.All -> ToggleableState.On
                        },
                        onClick = {
                            onAction(
                                BrowseAction.SetAllSelection(
                                    files = phase.files.map { it.file },
                                    selected = phase.selection != TriState.All,
                                ),
                            )
                        },
                    )
                    Text(
                        phase.directory,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    )
                }
                HorizontalDivider()
            }

            if (phase.files.isEmpty()) {
                item(key = "no-match") {
                    Text(
                        stringResource(R.string.browse_no_files_match, phase.filter),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                    )
                }
            }

            items(phase.files, key = { it.file.filename }) { shown ->
                FileRow(shown, onAction)
            }
        }
    }
}

@Composable
private fun FileRow(shown: ShownFile, onAction: (BrowseAction) -> Unit) {
    val file = shown.file
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = shown.selected,
            onCheckedChange = { onAction(BrowseAction.ToggleFileSelection(file)) },
        )
        if (file.isLocked) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = stringResource(R.string.browse_locked),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                file.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                fileMeta(file),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = { onAction(BrowseAction.Download(file)) },
            enabled = !file.isLocked,
        ) {
            Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.browse_download))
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

private fun baseName(path: String): String =
    path.trimEnd('\\', '/').substringAfterLast('\\').substringAfterLast('/')
