package com.matrix.smartpixel

import com.matrix.smartpixel.data.matchNames
import com.matrix.smartpixel.net.PlaylistItem
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistNamesTest {
    private fun item(effect: Int, seconds: Int = 10) = PlaylistItem(effect, seconds, 128, 128, 255)

    @Test
    fun namesFollowItemsThatMoved() {
        val saved = listOf(item(1) to "a", item(2) to "b", item(3) to "c")
        assertEquals(listOf("c", "a", "b"), matchNames(listOf(item(3), item(1), item(2)), saved))
    }

    @Test
    fun equalItemsKeepTheirOwnNames() {
        val saved = listOf(item(1) to "first", item(1) to "second")
        assertEquals(listOf("first", "second"), matchNames(listOf(item(1), item(1)), saved))
    }

    @Test
    fun anItemKeepsItsNameWhenOnlyItsSettingsDiffer() {
        assertEquals(listOf("a"), matchNames(listOf(item(1, 10)), listOf(item(1, 25) to "a")))
    }

    @Test
    fun unknownItemsHaveNoName() {
        assertEquals(listOf("", ""), matchNames(listOf(item(7), item(8)), listOf(item(1) to "a")))
        assertEquals(emptyList<String>(), matchNames(emptyList(), listOf(item(1) to "a")))
    }
}
