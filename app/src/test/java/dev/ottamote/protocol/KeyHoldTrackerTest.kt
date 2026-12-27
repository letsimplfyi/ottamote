package dev.ottamote.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyHoldTrackerTest {
    @Test
    fun tapSendsDownAndUp() {
        val events = mutableListOf<Pair<Int, Int>>()
        val tracker = KeyHoldTracker { key, direction -> events += key to direction; true }

        tracker.down(19)
        tracker.up(19)

        assertEquals(
            listOf(19 to AndroidTvProtocol.START_LONG, 19 to AndroidTvProtocol.END_LONG),
            events,
        )
    }

    @Test
    fun duplicateDownAndOrphanUpAreIgnored() {
        val events = mutableListOf<Pair<Int, Int>>()
        val tracker = KeyHoldTracker { key, direction -> events += key to direction; true }

        tracker.up(19)
        tracker.down(19)
        tracker.down(19)
        tracker.up(19)
        tracker.up(19)

        assertEquals(
            listOf(19 to AndroidTvProtocol.START_LONG, 19 to AndroidTvProtocol.END_LONG),
            events,
        )
    }

    @Test
    fun cancellationReleasesEveryHeldKey() {
        val events = mutableListOf<Pair<Int, Int>>()
        val tracker = KeyHoldTracker { key, direction -> events += key to direction; true }

        tracker.down(19)
        tracker.down(21)
        tracker.releaseAll()
        tracker.releaseAll()

        assertEquals(
            listOf(
                19 to AndroidTvProtocol.START_LONG,
                21 to AndroidTvProtocol.START_LONG,
                19 to AndroidTvProtocol.END_LONG,
                21 to AndroidTvProtocol.END_LONG,
            ),
            events,
        )
    }
}
