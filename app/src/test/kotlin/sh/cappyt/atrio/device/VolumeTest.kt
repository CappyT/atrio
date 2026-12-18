package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals

class VolumeTest {
    @Test
    fun eachPlaceIsOneIndex() {
        for (place in 0..15) assertEquals(place, volumeIndex(place, 15))
    }

    @Test
    fun aPlaceOutsideTheRangeStaysInside() {
        assertEquals(0, volumeIndex(-1, 15))
        assertEquals(15, volumeIndex(16, 15))
        assertEquals(0, volumeIndex(3, -1))
    }
}
