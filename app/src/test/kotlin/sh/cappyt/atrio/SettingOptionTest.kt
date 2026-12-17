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
    fun anUnknownKeyOrABadValueGivesNull() {
        assertNull(state.withSetting("pinned=a/b"))
        assertNull(state.withSetting("sounds=maybe"))
        assertNull(state.withSetting("backdrop=video"))
        assertNull(state.withSetting("sounds"))
        assertNull(state.withSetting(""))
    }
}
