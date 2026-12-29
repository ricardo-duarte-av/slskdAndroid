package com.slskdandroid.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for [flattenGroups]: which rows are visible and their segment positions. */
class FlattenGroupsTest {

    private data class Peer(val name: String, val folders: List<Folder>)
    private data class Folder(val path: String, val files: List<String>)

    private fun flatten(
        peers: List<Peer>,
        foldedPeers: Set<String> = emptySet(),
        collapsedFolders: Set<String> = emptySet(),
    ) = flattenGroups(
        peers = peers,
        peerKey = { "p:${it.name}" },
        peerExpanded = { it.name !in foldedPeers },
        folders = { it.folders },
        folderKey = { p, d -> "d:${p.name}/${d.path}" },
        folderExpanded = { p, d -> "${p.name}/${d.path}" !in collapsedFolders },
        files = { it.files },
        fileKey = { p, d, f -> "f:${p.name}/${d.path}/$f" },
    )

    private val alice = Peer("alice", listOf(Folder("a", listOf("1", "2")), Folder("b", listOf("3"))))
    private val bob = Peer("bob", listOf(Folder("c", listOf("4"))))

    @Test
    fun `empty list yields no rows`() {
        assertTrue(flatten(emptyList()).isEmpty())
    }

    @Test
    fun `expanded peer lists header, folders and files in order`() {
        val rows = flatten(listOf(alice))
        assertEquals(
            listOf("p:alice", "d:alice/a", "f:alice/a/1", "f:alice/a/2", "d:alice/b", "f:alice/b/3"),
            rows.map { it.key },
        )
        assertEquals(
            listOf(GroupRowKind.Peer, GroupRowKind.Folder, GroupRowKind.File, GroupRowKind.File, GroupRowKind.Folder, GroupRowKind.File),
            rows.map { it.kind },
        )
    }

    @Test
    fun `positions are indexed within each group and count the group`() {
        val rows = flatten(listOf(alice, bob))
        val aliceRows = rows.filter { it.peer == alice }
        val bobRows = rows.filter { it.peer == bob }
        assertEquals((0 until 6).toList(), aliceRows.map { it.index })
        assertTrue(aliceRows.all { it.count == 6 })
        assertEquals(listOf(0, 1, 2), bobRows.map { it.index })
        assertTrue(bobRows.all { it.count == 3 })
    }

    @Test
    fun `only the first group is flagged as first`() {
        val rows = flatten(listOf(alice, bob))
        assertTrue(rows.filter { it.peer == alice }.all { it.inFirstGroup })
        assertFalse(rows.filter { it.peer == bob }.any { it.inFirstGroup })
    }

    @Test
    fun `folded peer is a single-row group`() {
        val rows = flatten(listOf(alice, bob), foldedPeers = setOf("alice"))
        val aliceRows = rows.filter { it.peer == alice }
        assertEquals(listOf("p:alice"), aliceRows.map { it.key })
        assertEquals(0, aliceRows.single().index)
        assertEquals(1, aliceRows.single().count)
    }

    @Test
    fun `collapsed folder keeps its header but hides its files`() {
        val rows = flatten(listOf(alice), collapsedFolders = setOf("alice/a"))
        assertEquals(listOf("p:alice", "d:alice/a", "d:alice/b", "f:alice/b/3"), rows.map { it.key })
        assertTrue(rows.all { it.count == 4 })
    }

    @Test
    fun `file rows carry their folder and file`() {
        val file = flatten(listOf(bob)).single { it.kind == GroupRowKind.File }
        assertEquals(bob.folders.single(), file.folder)
        assertEquals("4", file.file)
    }

    @Test
    fun `repeated keys are made unique`() {
        val dup = Peer("carol", listOf(Folder("x", listOf("same", "same"))))
        val keys = flatten(listOf(dup)).map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(listOf("p:carol", "d:carol/x", "f:carol/x/same", "f:carol/x/same#2"), keys)
    }
}
