package sh.cappyt.atrio.icons

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class OwnerImagesTest {
    @Test
    fun nameIsTheFirst16HexDigitsOfTheSha256() {
        // sha256("a") = ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb
        assertEquals("ca978112ca1bbdca.png", ownerImageName("a"))
    }

    @Test
    fun nameDiffersPerComponentAndIsStable() {
        val a = ownerImageName("com.a/com.a.Main")
        assertEquals(a, ownerImageName("com.a/com.a.Main"))
        assertNotEquals(a, ownerImageName("com.b/com.b.Main"))
        assertTrue(Regex("[0-9a-f]{16}\\.png").matches(a))
    }

    @Test
    fun imageWithinTheLimitKeepsItsSize() {
        assertEquals(512 to 300, scaledSize(512, 300))
        assertEquals(100 to 40, scaledSize(100, 40))
    }

    @Test
    fun longerSideScalesToTheLimit() {
        assertEquals(512 to 307, scaledSize(1000, 600))
        assertEquals(256 to 512, scaledSize(1000, 2000))
        assertEquals(512 to 512, scaledSize(4096, 4096))
    }

    @Test
    fun scaledSideNeverReachesZero() {
        assertEquals(512 to 1, scaledSize(100_000, 1))
    }
}
