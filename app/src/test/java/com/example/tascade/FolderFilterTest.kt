package com.example.tascade

import com.example.tascade.model.Note
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderFilterTest {
    private val notes = listOf(
        Note(1, "a", "", 3, folderId = null),
        Note(2, "b", "", 2, folderId = 10),
        Note(3, "c", "", 1, folderId = 11)
    )

    @Test fun all() = assertEquals(listOf(1, 2, 3), notes.filterByFolder(FolderFilter.All).map { it.id })
    @Test fun unfiled() = assertEquals(listOf(1), notes.filterByFolder(FolderFilter.Unfiled).map { it.id })
    @Test fun inFolder() = assertEquals(listOf(2), notes.filterByFolder(FolderFilter.InFolder(10)).map { it.id })
}
