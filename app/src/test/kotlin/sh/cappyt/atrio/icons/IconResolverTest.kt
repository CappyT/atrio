package sh.cappyt.atrio.icons

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

private class FakeSources : IconSources {
    val masks = mutableMapOf<IconSource, ByteArray?>()
    val failing = mutableSetOf<IconSource>()
    val installed = mutableSetOf<String>()
    val calls = mutableListOf<IconSource>()
    var packAsked: String? = null

    private fun answer(source: IconSource): ByteArray? {
        calls += source
        if (source in failing) error("$source fails")
        return masks[source]
    }

    override fun owner(component: String) = answer(IconSource.Owner)
    override fun monochrome(component: String) = answer(IconSource.Monochrome)
    override fun pack(packageName: String, component: String): ByteArray? {
        packAsked = packageName
        return answer(IconSource.Pack)
    }
    override fun silhouette(component: String) = answer(IconSource.Silhouette)
    override fun packInstalled(packageName: String) = packageName in installed
}

class IconResolverTest {
    private val app = "com.a/com.a.Main"
    private val sources = FakeSources().apply {
        masks[IconSource.Owner] = byteArrayOf(1)
        masks[IconSource.Monochrome] = byteArrayOf(2)
        masks[IconSource.Pack] = byteArrayOf(3)
        masks[IconSource.Silhouette] = byteArrayOf(4)
        installed += "pack.one"
    }
    private val resolver = IconResolver(sources)

    private fun resolve(pack: String? = "pack.one") = resolver.resolve(app, pack)

    @Test
    fun ownerImageWinsOverEverySource() {
        val icon = resolve()!!
        assertEquals(IconSource.Owner, icon.source)
        assertContentEquals(byteArrayOf(1), icon.mask)
        assertEquals(listOf(IconSource.Owner), sources.calls)
    }

    @Test
    fun monochromeLayerComesSecond() {
        sources.masks[IconSource.Owner] = null
        assertEquals(IconSource.Monochrome, resolve()!!.source)
    }

    @Test
    fun packComesThird() {
        sources.masks[IconSource.Owner] = null
        sources.masks[IconSource.Monochrome] = null
        assertEquals(IconSource.Pack, resolve()!!.source)
        assertEquals("pack.one", sources.packAsked)
    }

    @Test
    fun silhouetteComesLast() {
        sources.masks[IconSource.Owner] = null
        sources.masks[IconSource.Monochrome] = null
        sources.masks[IconSource.Pack] = null
        val icon = resolve()!!
        assertEquals(IconSource.Silhouette, icon.source)
        assertContentEquals(byteArrayOf(4), icon.mask)
    }

    @Test
    fun failingSourcesFallToTheNextOne() {
        sources.failing += setOf(IconSource.Owner, IconSource.Monochrome, IconSource.Pack)
        assertEquals(IconSource.Silhouette, resolve()!!.source)
        assertEquals(
            listOf(IconSource.Owner, IconSource.Monochrome, IconSource.Pack, IconSource.Silhouette),
            sources.calls,
        )
    }

    @Test
    fun noSourceGivesNull() {
        sources.masks.keys.toList().forEach { sources.masks[it] = null }
        assertNull(resolve())
    }

    @Test
    fun packIsSkippedWhenNoneIsSelected() {
        sources.masks[IconSource.Owner] = null
        sources.masks[IconSource.Monochrome] = null
        assertEquals(IconSource.Silhouette, resolve(null)!!.source)
        assertEquals(IconSource.Silhouette, resolve("")!!.source)
        assertEquals(null, sources.packAsked)
    }

    @Test
    fun packIsSkippedWhileItIsNotInstalled() {
        sources.masks[IconSource.Owner] = null
        sources.masks[IconSource.Monochrome] = null
        assertEquals(IconSource.Silhouette, resolve("pack.gone")!!.source)
        assertEquals(null, resolver.activePack("pack.gone"))
        assertEquals("pack.one", resolver.activePack("pack.one"))
        assertEquals(null, sources.packAsked)
    }

    @Test
    fun maskIsCachedPerSource() {
        resolve()
        resolve()
        assertEquals(listOf(IconSource.Owner), sources.calls)
    }

    @Test
    fun invalidateMakesTheNextCallAskTheSourcesAgain() {
        resolve()
        sources.masks[IconSource.Owner] = null
        resolver.invalidate()
        assertEquals(IconSource.Monochrome, resolve()!!.source)
    }

    @Test
    fun changeOfThePackThatAppliesClearsTheCache() {
        sources.masks[IconSource.Owner] = null
        sources.masks[IconSource.Monochrome] = null
        sources.installed += "pack.two"
        resolve("pack.one")
        sources.masks[IconSource.Pack] = byteArrayOf(9)
        assertContentEquals(byteArrayOf(3), resolve("pack.one")!!.mask)
        assertContentEquals(byteArrayOf(9), resolve("pack.two")!!.mask)
        assertEquals("pack.two", sources.packAsked)
    }

    @Test
    fun uninstallOfTheSelectedPackClearsItsMasks() {
        sources.masks[IconSource.Owner] = null
        sources.masks[IconSource.Monochrome] = null
        assertEquals(IconSource.Pack, resolve()!!.source)
        sources.installed.clear()
        assertEquals(IconSource.Silhouette, resolve()!!.source)
    }
}
