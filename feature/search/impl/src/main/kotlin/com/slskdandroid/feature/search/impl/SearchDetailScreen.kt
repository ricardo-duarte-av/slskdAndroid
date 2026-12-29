package com.slskdandroid.feature.search.impl

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.slskdandroid.core.designsystem.component.asString
import com.slskdandroid.core.designsystem.component.containerTransform
import com.slskdandroid.core.designsystem.component.flattenGroups
import com.slskdandroid.core.designsystem.component.formatBitRateLocalized
import com.slskdandroid.core.designsystem.component.formatBytes
import com.slskdandroid.core.designsystem.component.formatDurationLocalized
import com.slskdandroid.core.designsystem.component.peerTransformKey
import com.slskdandroid.core.designsystem.component.qualityLabelLocalized
import com.slskdandroid.core.designsystem.component.resultGroupColors
import com.slskdandroid.core.designsystem.component.resultGroupRowPadding
import com.slskdandroid.core.designsystem.component.resultGroupShapes
import com.slskdandroid.core.designsystem.component.sharedElementTransition
import com.slskdandroid.core.designsystem.testing.SlskdTestTags
import com.slskdandroid.core.model.SearchResultFile
import kotlin.math.min

private const val PAGE_SIZE = 5

@Composable
internal fun SearchDetailRoute(
    searchId: String,
    onBack: () -> Unit,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
    viewModel: SearchDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SearchDetailScreen(
        searchId = searchId,
        uiState = uiState,
        onAction = viewModel::onAction,
        onBack = onBack,
        onBrowseUser = onBrowseUser,
        onUserInfo = onUserInfo,
        onChatUser = onChatUser,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SearchDetailScreen(
    searchId: String,
    uiState: SearchDetailUiState,
    onAction: (SearchDetailAction) -> Unit,
    onBack: () -> Unit,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val selecting = uiState.selectedCount > 0

    Scaffold(
        // This screen is the container its search-list row grows into (container transform);
        // back — button or predictive gesture — shrinks it back into the row.
        modifier = Modifier
            .containerTransform(searchTransformKey(searchId))
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.search_detail_back),
                        )
                    }
                },
                title = {
                    Text(
                        uiState.searchText.ifBlank { stringResource(R.string.search_detail_results) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.sharedElementTransition(searchTitleKey(searchId)),
                    )
                },
            )
        },
        // Multi-select actions float over the results (Expressive floating toolbar) instead of
        // occupying a bottom bar; they spring in with the first selection.
        floatingActionButton = {
            SelectionToolbar(
                visible = selecting,
                summary = stringResource(
                    R.string.search_selection_summary,
                    pluralStringResource(R.plurals.search_selected_files, uiState.selectedCount, uiState.selectedCount),
                    formatBytes(uiState.selectedSizeBytes),
                ),
                clearLabel = stringResource(R.string.search_clear),
                onClear = { onAction(SearchDetailAction.ClearSelection) },
                primaryIcon = Icons.Filled.Download,
                primaryLabel = stringResource(R.string.search_download_selected),
                onPrimary = { onAction(SearchDetailAction.DownloadSelected) },
            )
        },
        floatingActionButtonPosition = FabPosition.Center,
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (val phase = uiState.phase) {
                Phase.Loading -> CenteredLoading(stringResource(R.string.search_detail_loading))

                is Phase.Error -> CenteredMessage(phase.message.asString(), MaterialTheme.colorScheme.error)

                is Phase.Loaded -> {
                    if (!phase.isComplete) {
                        // Wavy, to match the transfer progress bars in Downloads/Uploads.
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    LoadedResults(phase, uiState.options, selecting, onAction, onBrowseUser, onUserInfo, onChatUser)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadedResults(
    phase: Phase.Loaded,
    options: SearchOptions,
    selecting: Boolean,
    onAction: (SearchDetailAction) -> Unit,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
) {
    // Peer → folder → file as one connected (segmented) group per peer, rather than cards nested
    // in cards. Every visible row is its own lazy item, so long folders virtualize and
    // collapse/expand animates row by row through animateItem().
    val rows = remember(phase.responses) {
        flattenGroups(
            peers = phase.responses,
            peerKey = { "peer-${it.username}" },
            peerExpanded = { !it.folded },
            folders = { it.directories },
            folderKey = { peer, dir -> "dir-${peer.username}-${dir.directory}" },
            folderExpanded = { _, dir -> !dir.collapsed },
            files = { it.files },
            fileKey = { peer, _, shown -> "file-${peer.username}-${shown.file.filename}" },
        )
    }
    ReadableWidth {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = if (selecting) SelectionToolbarClearance else 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item(key = "options") { OptionsPanel(options, onAction) }

            if (phase.responses.isEmpty()) {
                item(key = "empty") {
                    if (phase.isComplete) {
                        CenteredMessage(stringResource(R.string.search_detail_no_results))
                    } else {
                        CenteredLoading(stringResource(R.string.search_detail_searching))
                    }
                }
            }

            items(rows, key = { it.key }, contentType = { it.kind }) { row ->
                val modifier = Modifier
                    .animateItem()
                    .resultGroupRowPadding(row)
                    .fillMaxWidth()
                when (row.kind) {
                    GroupRowKind.Peer -> PeerHeader(
                        response = row.peer,
                        index = row.index,
                        count = row.count,
                        onToggle = { onAction(SearchDetailAction.TogglePeer(row.peer.username)) },
                        onBrowseUser = onBrowseUser,
                        onUserInfo = onUserInfo,
                        onChatUser = onChatUser,
                        modifier = modifier.testTag(SlskdTestTags.SEARCH_PEER_CARD),
                    )

                    GroupRowKind.Folder -> DirectoryHeader(
                        username = row.peer.username,
                        dir = checkNotNull(row.folder),
                        index = row.index,
                        count = row.count,
                        onAction = onAction,
                        modifier = modifier,
                    )

                    GroupRowKind.File -> FileRow(
                        username = row.peer.username,
                        shown = checkNotNull(row.file),
                        index = row.index,
                        count = row.count,
                        onAction = onAction,
                        modifier = modifier,
                    )
                }
            }

            item(key = "pager") {
                Pager(
                    remainingCount = phase.remainingCount,
                    filteredCount = phase.filteredCount,
                    onShowMore = { onAction(SearchDetailAction.ShowMore) },
                )
            }
        }
    }
}

@Composable
private fun OptionsPanel(
    options: SearchOptions,
    onAction: (SearchDetailAction) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Sort + the three view switches as one scrollable chip row: same controls, a fraction of
        // the vertical space the stacked switch rows took.
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SortChip(options.sort, onSelect = { onAction(SearchDetailAction.SetSort(it)) })
            OptionChip(stringResource(R.string.search_hide_locked), options.hideLocked) {
                onAction(SearchDetailAction.ToggleHideLocked)
            }
            OptionChip(stringResource(R.string.search_hide_no_free_slots), options.hideNoFreeSlots) {
                onAction(SearchDetailAction.ToggleHideNoFreeSlots)
            }
            OptionChip(stringResource(R.string.search_fold_results), options.foldResults) {
                onAction(SearchDetailAction.ToggleFold)
            }
        }

        OutlinedTextField(
            value = options.filterText,
            onValueChange = { onAction(SearchDetailAction.SetFilter(it)) },
            label = { Text(stringResource(R.string.search_filter_label)) },
            placeholder = {
                Text(FILTER_PLACEHOLDER, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            },
            singleLine = true,
            trailingIcon = {
                if (options.filterText.isNotEmpty()) {
                    IconButton(onClick = { onAction(SearchDetailAction.ClearFilter) }) {
                        Icon(
                            Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.search_clear_filter),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The sort choice as a chip that opens the same menu of orderings. */
@Composable
private fun SortChip(sort: ResultSort, onSelect: (ResultSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { expanded = true },
            label = { Text(stringResource(sort.labelRes)) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ResultSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.labelRes)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

/** An on/off view option (formerly a switch row). FilterChip carries checkbox semantics. */
@Composable
private fun OptionChip(label: String, checked: Boolean, onToggle: () -> Unit) {
    FilterChip(
        selected = checked,
        onClick = onToggle,
        label = { Text(label) },
        leadingIcon = if (checked) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
    )
}

/** A peer's header: the first segment of its group. Tap folds/unfolds; overflow has Info/Browse/Chat. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeerHeader(
    response: ShownResponse,
    index: Int,
    count: Int,
    onToggle: () -> Unit,
    onBrowseUser: (String) -> Unit,
    onUserInfo: (String) -> Unit,
    onChatUser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shapes = resultGroupShapes(index, count)
    val toggleLabel = stringResource(if (response.folded) R.string.search_expand else R.string.search_collapse)
    SegmentedListItem(
        onClick = onToggle,
        shapes = shapes,
        colors = resultGroupColors(GroupRowKind.Peer),
        // The header is what grows into the peer's Users / Browse / Chat page.
        modifier = modifier.containerTransform(peerTransformKey(response.username), shape = shapes.shape),
        leadingContent = {
            ExpandChevron(
                expanded = !response.folded,
                contentDescription = toggleLabel,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        trailingContent = { PeerOverflowMenu(response.username, onBrowseUser, onUserInfo, onChatUser) },
    ) {
        val slot = stringResource(
            if (response.hasFreeUploadSlot) R.string.search_peer_free_slot else R.string.search_peer_no_slot,
        )
        Text(
            stringResource(
                R.string.search_peer_summary,
                response.username,
                response.fileCount,
                slot,
                response.uploadSpeed / 1024,
                response.queueLength,
            ),
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
                contentDescription = stringResource(R.string.search_more_actions_for, username),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.search_info)) },
                onClick = {
                    expanded = false
                    onUserInfo(username)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.search_browse_user)) },
                onClick = {
                    expanded = false
                    onBrowseUser(username)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.search_chat)) },
                onClick = {
                    expanded = false
                    onChatUser(username)
                },
            )
        }
    }
}

/** A folder: an in-group sub-header. Tap collapses its files; long-press selects/deselects them all. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DirectoryHeader(
    username: String,
    dir: ShownDirectory,
    index: Int,
    count: Int,
    onAction: (SearchDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectAll = dir.selection != TriState.All
    val selectionLabel = stringResource(
        if (selectAll) R.string.search_select_all_in_folder else R.string.search_deselect_all_in_folder,
    )
    val setSelection = {
        onAction(
            SearchDetailAction.SetDirectorySelection(
                username = username,
                files = dir.files.map { it.file },
                selected = selectAll,
            ),
        )
    }
    SegmentedListItem(
        onClick = { onAction(SearchDetailAction.ToggleDirectoryCollapse(username, dir.directory)) },
        onLongClick = setSelection,
        onLongClickLabel = selectionLabel,
        shapes = resultGroupShapes(index, count),
        colors = resultGroupColors(GroupRowKind.Folder),
        // Also expose the long-press as a named action, so it's reachable from TalkBack's
        // actions menu rather than only as an unlabelled double-tap-and-hold.
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction(selectionLabel) { setSelection(); true })
        },
        leadingContent = {
            ExpandChevron(
                expanded = !dir.collapsed,
                contentDescription = stringResource(
                    if (dir.collapsed) R.string.search_expand_directory else R.string.search_collapse_directory,
                ),
                modifier = Modifier.size(20.dp),
            )
        },
        trailingContent = when {
            dir.expanding -> {
                { LoadingIndicator(modifier = Modifier.size(32.dp)) }
            }

            !dir.expanded -> {
                {
                    IconButton(
                        onClick = { onAction(SearchDetailAction.ExpandDirectory(username, dir.directory)) },
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.search_directory_files),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            else -> null
        },
    ) {
        // No ellipsis: the full remote path scrolls horizontally so long paths stay readable.
        Text(
            dir.directory.ifBlank { stringResource(R.string.search_root_directory) },
            style = MaterialTheme.typography.labelLarge,
            color = if (dir.selection == TriState.None) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

/**
 * A file: a toggleable segment (tap the row or its checkbox to select; selection morphs the
 * segment's shape and tints it), with the quick single-file download on the trailing edge.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FileRow(
    username: String,
    shown: ShownFile,
    index: Int,
    count: Int,
    onAction: (SearchDetailAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val file = shown.file
    SegmentedListItem(
        checked = shown.selected,
        onCheckedChange = { onAction(SearchDetailAction.ToggleFileSelection(username, file)) },
        shapes = resultGroupShapes(index, count),
        colors = resultGroupColors(GroupRowKind.File),
        modifier = modifier,
        leadingContent = { Checkbox(checked = shown.selected, onCheckedChange = null) },
        trailingContent = {
            FilledTonalIconButton(
                onClick = { onAction(SearchDetailAction.Download(username, file)) },
                enabled = !file.isLocked,
            ) {
                Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.search_download))
            }
        },
        supportingContent = {
            Text(
                fileMeta(file),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (file.isLocked) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.search_locked),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                file.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Pager(
    remainingCount: Int,
    filteredCount: Int,
    onShowMore: () -> Unit,
) {
    val hidden = stringResource(R.string.search_hidden_by_filters, filteredCount)
    when {
        remainingCount > 0 -> Button(
            onClick = onShowMore,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            Text(
                stringResource(
                    R.string.search_show_more,
                    min(remainingCount, PAGE_SIZE),
                    remainingCount,
                    hidden,
                ),
            )
        }

        filteredCount > 0 -> Button(
            onClick = {},
            shapes = ButtonDefaults.shapes(),
            enabled = false,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            Text(stringResource(R.string.search_all_shown, hidden))
        }
    }
}

@Composable
private fun CenteredMessage(
    message: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

/** size · bitrate · quality · length · type, omitting parts slskd didn't report. */
@Composable
private fun fileMeta(file: SearchResultFile): String = buildList {
    add(formatBytes(file.sizeBytes))
    file.bitRate?.let { add(formatBitRateLocalized(it)) }
    qualityLabelLocalized(file.bitDepth, file.sampleRate)?.let { add(it) }
    file.lengthSeconds?.let { add(formatDurationLocalized(it)) }
    file.extension?.takeIf { it.isNotBlank() }?.let { add(it.trimStart('.').uppercase()) }
}.joinToString(" · ")



