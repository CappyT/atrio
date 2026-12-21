package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.store.HubState

class SettingOptionTest {
    private val state = HubState()

    @Test
    fun aKnownKeyWritesItsValue() {
        assertEquals(false, state.withSetting("sounds=false")?.sounds)
        assertEquals(false, state.withSetting("haptics=false")?.haptics)
        assertEquals("wallpaper", state.withSetting("backdrop=wallpaper")?.backdrop)
        assertEquals("landscape", state.withSetting("backdrop=wallpaper")?.withSetting("backdrop=landscape")?.backdrop)
        assertEquals("org.pack", state.withSetting("icon_pack=org.pack")?.iconPack)
        assertEquals("", state.withSetting("icon_pack=org.pack")?.withSetting("icon_pack=")?.iconPack)
        assertEquals(true, state.withSetting("setup_done=true")?.setupDone)
    }

    @Test
    fun theKeysOfTheOverlayWriteTheirFields() {
        assertEquals(true, state.withSetting("readings_over_apps=true")?.readingsOverApps)
        assertEquals(false, state.withSetting("readings_over_apps=true")?.withSetting("readings_over_apps=false")?.readingsOverApps)
        assertEquals(true, state.withSetting("home_protection=true")?.homeProtection)
        assertEquals(false, state.withSetting("home_protection=false")?.homeProtection)
        assertEquals(true, state.withSetting("overlay_setup_done=true")?.overlaySetupDone)
        assertEquals(false, state.withSetting("overlay_setup_done=true")?.withSetting("overlay_setup_done=false")?.overlaySetupDone)
    }

    @Test
    fun homeProtectionNullReturnsTheFieldToItsDefault() {
        val set = state.withSetting("home_protection=true")
        assertEquals(true, set?.homeProtection)
        val cleared = set?.withSetting("home_protection=null")
        assertEquals(HubState(), cleared)
        assertNull(cleared?.homeProtection)
        assertEquals(HubState(), state.withSetting("home_protection=null"))
    }

    @Test
    fun aValueThatDoesNotFitAnOverlayKeyGivesNull() {
        assertNull(state.withSetting("readings_over_apps=null"))
        assertNull(state.withSetting("readings_over_apps=yes"))
        assertNull(state.withSetting("home_protection=maybe"))
        assertNull(state.withSetting("home_protection="))
        assertNull(state.withSetting("home_protection=NULL"))
        assertNull(state.withSetting("overlay_setup_done=1"))
        assertNull(state.withSetting("overlay_setup_done=null"))
    }

    @Test
    fun pinnedAndHiddenTakeAListOfComponents() {
        val pinned = state.withSetting("pinned=a/b,c/d")
        assertEquals(listOf("a/b", "c/d"), pinned?.pinned)
        val hidden = pinned?.withSetting("hidden=c/d,e/f")
        assertEquals(setOf("c/d", "e/f"), hidden?.hidden)
        assertEquals(listOf("a/b"), hidden?.pinned)
        assertEquals(emptyList(), pinned?.withSetting("pinned=")?.pinned)
        assertEquals(listOf("a.b/a.b.Main", "c/d.E"), state.withSetting("pinned=a.b/.Main,c/d.E")?.pinned)
    }

    @Test
    fun anUnknownKeyOrABadValueGivesNull() {
        assertNull(state.withSetting("opened=a/b"))
        assertNull(state.withSetting("sounds=maybe"))
        assertNull(state.withSetting("backdrop=video"))
        assertNull(state.withSetting("sounds"))
        assertNull(state.withSetting(""))
    }

    @Test
    fun aComponentWithNoSlashIsIgnoredAndTheOthersStay() {
        assertEquals(listOf("a/b", "c/d"), state.withSetting("pinned=a/b,junk, c/d ,")?.pinned)
        assertEquals(setOf("a/b"), state.withSetting("hidden=junk,a/b")?.hidden)
    }

    @Test
    fun aListWithNoUsableComponentGivesNull() {
        assertNull(state.withSetting("pinned=junk"))
        assertNull(state.withSetting("hidden= a.b , c.d "))
    }
}
