package ru.sk48.poster.vm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import ru.sk48.poster.LayoutMode

class DraftTest {
    @Test fun publishingSkipsDraftChangesAndPreferenceWrites() {
        val draft = UiState(publishing = true, message = "Пост")
        val updated = draft.editDraft {
            error("An edit must not run while publishing")
        }
        assertSame(draft, updated)
    }

    @Test fun editsResumeAfterPublication() {
        val draft = UiState(publishing = true).copy(publishing = false)
        val updated = draft.editDraft { copy(layout = LayoutMode.GRID, message = "Пост") }
        assertEquals(LayoutMode.GRID, updated.layout)
        assertEquals("Пост", updated.message)
    }
}