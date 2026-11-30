package com.saturne.cut.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CardSheetColumnsTest {

    @Test
    fun postersGrowWhenThereIsLittleToShow() {
        assertEquals(1, workColumns(count = 2, storyLength = 2000))
        assertEquals(2, workColumns(count = 9, storyLength = 0))
        assertEquals(3, workColumns(count = 9, storyLength = 2000))
    }

    @Test
    fun portraitsGrowWhenThereAreFewPeople() {
        assertEquals(1, peopleColumns(1))
        assertEquals(2, peopleColumns(4))
        assertEquals(3, peopleColumns(9))
    }
}
