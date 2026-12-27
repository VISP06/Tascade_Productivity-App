package com.example.tascade

import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import org.junit.Assert.assertEquals
import org.junit.Test

class TagFilterTest {
    private val notes = listOf(Note(1, "a", "", 3), Note(2, "b", "", 2, folderId = 5), Note(3, "c", "", 1))
    private val refs = listOf(NoteTagCrossRef(1, 7), NoteTagCrossRef(2, 7), NoteTagCrossRef(2, 8))

    @Test fun noFilterKeepsAll() = assertEquals(listOf(1, 2, 3), notes.filterByTag(null, refs).map { it.id })
    @Test fun oneTag() = assertEquals(listOf(1, 2), notes.filterByTag(7, refs).map { it.id })
    @Test fun otherTag() = assertEquals(listOf(2), notes.filterByTag(8, refs).map { it.id })
    @Test fun combinesWithFolder() =
        assertEquals(listOf(2), notes.filterByFolder(FolderFilter.InFolder(5)).filterByTag(7, refs).map { it.id })
}
