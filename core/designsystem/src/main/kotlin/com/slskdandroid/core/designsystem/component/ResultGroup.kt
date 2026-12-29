package com.slskdandroid.core.designsystem.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Where a row sits in a peer → folder → file hierarchy. */
enum class GroupRowKind { Peer, Folder, File }

/**
 * One visible row of a flattened result group (see [flattenGroups]). [index]/[count] give its
 * position inside its peer's group, which is what picks the segmented shape (large outer
 * corners on the first/last row, small inner corners in between).
 */
data class GroupedRow<P, D, F>(
    val key: String,
    val kind: GroupRowKind,
    val peer: P,
    val folder: D?,
    val file: F?,
    val index: Int,
    val count: Int,
    /** True for the rows of the first group in the list (no gap above its header). */
    val inFirstGroup: Boolean,
)

/**
 * Flattens a peer → folder → file hierarchy into the rows that are currently visible, so a
 * `LazyColumn` can emit each one as its own keyed item (each row virtualizes separately, and
 * collapse/expand animates through `animateItem()`).
 *
 * A collapsed peer contributes only its header; a collapsed folder contributes its header but no
 * files. Keys should be unique across the whole list; a repeat (e.g. a peer sharing the same path
 * twice) is disambiguated with a `#n` suffix, because duplicate keys crash a `LazyColumn`.
 */
fun <P, D, F> flattenGroups(
    peers: List<P>,
    peerKey: (P) -> String,
    peerExpanded: (P) -> Boolean,
    folders: (P) -> List<D>,
    folderKey: (P, D) -> String,
    folderExpanded: (P, D) -> Boolean,
    files: (D) -> List<F>,
    fileKey: (P, D, F) -> String,
): List<GroupedRow<P, D, F>> {
    val out = ArrayList<GroupedRow<P, D, F>>()
    val seen = HashMap<String, Int>()
    fun unique(key: String): String {
        val n = seen.getOrElse(key) { 0 } + 1
        seen[key] = n
        return if (n == 1) key else "$key#$n"
    }
    peers.forEachIndexed { peerIndex, peer ->
        // Collect this group's rows first: every row needs the group's final count.
        val group = ArrayList<Triple<String, GroupRowKind, Pair<D?, F?>>>()
        group += Triple(peerKey(peer), GroupRowKind.Peer, null to null)
        if (peerExpanded(peer)) {
            for (folder in folders(peer)) {
                group += Triple(folderKey(peer, folder), GroupRowKind.Folder, folder to null)
                if (folderExpanded(peer, folder)) {
                    for (file in files(folder)) {
                        group += Triple(fileKey(peer, folder, file), GroupRowKind.File, folder to file)
                    }
                }
            }
        }
        group.forEachIndexed { i, (key, kind, payload) ->
            out += GroupedRow(
                key = unique(key),
                kind = kind,
                peer = peer,
                folder = payload.first,
                file = payload.second,
                index = i,
                count = group.size,
                inFirstGroup = peerIndex == 0,
            )
        }
    }
    return out
}

/** Gap between two peers' groups; rows *inside* a group sit [ListItemDefaults.SegmentedGap] apart. */
val ResultGroupSpacing: Dp = 12.dp

/** Horizontal inset of result groups from the screen edge. */
val ResultGroupInset: Dp = 12.dp

/**
 * Standard outer padding for a [GroupedRow]: the side inset, plus the inter-group gap above a
 * group's first row (except the very first group).
 */
fun Modifier.resultGroupRowPadding(row: GroupedRow<*, *, *>): Modifier = padding(
    PaddingValues(
        start = ResultGroupInset,
        end = ResultGroupInset,
        top = if (row.index == 0 && !row.inFirstGroup) ResultGroupSpacing else 0.dp,
    ),
)

/** Segmented shapes for a row at [index] of [count]: connected-group corners plus press/select morphs. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun resultGroupShapes(index: Int, count: Int): ListItemShapes =
    ListItemDefaults.segmentedShapes(index = index, count = count)

/**
 * Segmented list colors for a row of [kind]. Container tonality follows the row's depth through
 * [nestedCardColor] (so the Settings → Card style Neutral/Accent choice still applies); a selected
 * row takes the secondary container, as selected transfer/result rows always have.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun resultGroupColors(kind: GroupRowKind): ListItemColors {
    val depth = when (kind) {
        GroupRowKind.Peer -> 0
        GroupRowKind.Folder -> 1
        GroupRowKind.File -> 2
    }
    return ListItemDefaults.segmentedColors(
        containerColor = nestedCardColor(depth),
        contentColor = nestedCardContentColor(depth),
        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}
