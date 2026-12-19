package sh.cappyt.atrio.capture

import kotlin.test.Test
import kotlin.test.assertEquals

class MuxGateTest {
    private val log = mutableListOf<String>()
    private fun gate(tracks: Int) = MuxGate<String>(tracks, { log += "start" }) { log += it }

    @Test
    fun samplesWaitUntilEachTrackIsAnnouncedThenGoInOrder() {
        val gate = gate(2)
        gate.add("a1")
        gate.announceTrack("audio")
        gate.add("v1")
        assertEquals(emptyList(), log)
        gate.announceTrack("video")
        gate.add("a2")
        assertEquals(listOf("start", "a1", "v1", "a2"), log)
    }

    @Test
    fun oneTrackStartsAtItsFirstAnnouncement() {
        val gate = gate(1)
        gate.announceTrack("video")
        gate.add("v1")
        assertEquals(listOf("start", "v1"), log)
    }

    @Test
    fun theMuxerStartsOnce() {
        val gate = gate(1)
        gate.announceTrack("video")
        gate.announceTrack("video")
        assertEquals(listOf("start"), log)
    }

    @Test
    fun aTrackAnnouncedTwiceDoesNotStartWithoutTheOtherTrack() {
        val gate = gate(2)
        gate.announceTrack("video")
        gate.announceTrack("video")
        assertEquals(emptyList(), log)
        gate.announceTrack("audio")
        assertEquals(listOf("start"), log)
    }
}
