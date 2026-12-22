package moe.megurine.music.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueOpsTest {
    @Test
    fun moveItemWithinBounds() {
        val list = listOf("a", "b", "c", "d")
        assertEquals(listOf("a", "c", "d", "b"), moveQueueItem(list, 1, 3))
        assertEquals(listOf("b", "a", "c", "d"), moveQueueItem(list, 1, 0))
        assertNull(moveQueueItem(list, 1, 1))
        assertNull(moveQueueItem(list, -1, 2))
        assertNull(moveQueueItem(list, 0, 4))
        assertNull(moveQueueItem(emptyList<String>(), 0, 0))
    }

    @Test
    fun insertAfterCurrentClamps() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("a", "x", "b", "c"), insertAfterCurrent(list, 0, "x"))
        assertEquals(listOf("a", "b", "c", "x"), insertAfterCurrent(list, 2, "x"))
        assertEquals(listOf("x"), insertAfterCurrent(emptyList(), -1, "x"))
        assertEquals(listOf("a", "x"), insertAfterCurrent(listOf("a"), 9, "x"))
    }

    @Test
    fun appendAndRemove() {
        assertEquals(listOf("a", "b"), appendQueueItem(listOf("a"), "b"))
        assertEquals(listOf("b"), removeQueueItemAt(listOf("a", "b"), 0))
        assertNull(removeQueueItemAt(listOf("a"), 3))
        assertNull(removeQueueItemAt(emptyList<String>(), 0))
    }
}
