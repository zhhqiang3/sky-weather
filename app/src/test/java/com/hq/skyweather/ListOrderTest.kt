package com.hq.skyweather

import com.hq.skyweather.data.moved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ListOrderTest {

    @Test
    fun movesItemDown() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").moved(0, 2))
    }

    @Test
    fun movesItemUp() {
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").moved(2, 0))
    }

    @Test
    fun keepsOrderWhenSameOrOutOfRange() {
        val list = listOf("a", "b")
        assertSame(list, list.moved(0, 0))
        assertSame(list, list.moved(-1, 1))
        assertSame(list, list.moved(0, 5))
    }
}
