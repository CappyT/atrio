package sh.cappyt.atrio.icons

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IconCacheTest {
    private val app = "com.a/com.a.Main"

    @Test
    fun aComputedMaskIsKept() {
        val cache = IconCache()
        var runs = 0
        repeat(2) { cache.getOrPut(app, IconSource.Pack) { runs++; byteArrayOf(1) } }
        assertEquals(1, runs)
    }

    @Test
    fun aMissingMaskIsNotKept() {
        val cache = IconCache()
        assertNull(cache.getOrPut(app, IconSource.Pack) { null })
        assertContentEquals(byteArrayOf(2), cache.getOrPut(app, IconSource.Pack) { byteArrayOf(2) })
    }

    @Test
    fun aComputeThatBeganBeforeAClearDoesNotWrite() {
        val cache = IconCache()
        val early = cache.getOrPut(app, IconSource.Pack) {
            cache.clear()
            byteArrayOf(1)
        }
        // The caller still gets its mask, but the cache holds nothing.
        assertContentEquals(byteArrayOf(1), early)
        assertContentEquals(byteArrayOf(2), cache.getOrPut(app, IconSource.Pack) { byteArrayOf(2) })
    }

    @Test
    fun aComputeThatBeganAfterAClearWrites() {
        val cache = IconCache()
        cache.clear()
        cache.getOrPut(app, IconSource.Pack) { byteArrayOf(1) }
        assertContentEquals(byteArrayOf(1), cache.getOrPut(app, IconSource.Pack) { byteArrayOf(9) })
    }

    @Test
    fun aClearEmptiesTheCache() {
        val cache = IconCache()
        cache.getOrPut(app, IconSource.Pack) { byteArrayOf(1) }
        cache.clear()
        assertContentEquals(byteArrayOf(2), cache.getOrPut(app, IconSource.Pack) { byteArrayOf(2) })
    }
}
