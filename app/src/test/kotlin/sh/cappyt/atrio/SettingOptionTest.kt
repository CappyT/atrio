package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.schemes.SchemeJson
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

    @Test
    fun aProfileKeyStoresAValidProfile() {
        val set = state.withSetting("profile:org.dolphinemu=performance=2;fan_mode=5")
        assertEquals(mapOf("org.dolphinemu" to "performance=2;fan_mode=5"), set?.profiles)
        assertEquals(
            mapOf("org.dolphinemu" to "refresh_rate=60"),
            set?.withSetting("profile:org.dolphinemu=refresh_rate=60")?.profiles,
        )
    }

    @Test
    fun aProfileTextThatIsNotValidIsRefused() {
        assertNull(state.withSetting("profile:org.dolphinemu="))
        assertNull(state.withSetting("profile:org.dolphinemu=performance=9"))
        assertNull(state.withSetting("profile:org.dolphinemu=fan_speed=50"))
        assertNull(state.withSetting("profile:=performance=1"))
    }

    @Test
    fun aProfileKeyWithNullRemovesTheProfile() {
        val set = state.withSetting("profile:a=performance=1")?.withSetting("profile:b=performance=2")
        assertEquals(mapOf("b" to "performance=2"), set?.withSetting("profile:a=null")?.profiles)
        assertEquals(state, state.withSetting("profile:a=null"))
    }

    @Test
    fun profileStateNullClearsTheState() {
        val set = state.copy(profileState = "active=a")
        assertNull(set.withSetting("profile_state=null")?.profileState)
        assertEquals(state, state.withSetting("profile_state=null"))
        assertNull(state.withSetting("profile_state=active=a"))
    }

    @Test
    fun aSchemeKeyStoresAValidSchemeAndNullRemovesIt() {
        val set = state.withSetting("""scheme:a={"keyConfigs":[{"name":"A","type":4001}]}""")
        assertEquals(listOf("A"), set?.schemes?.get("a")?.let(SchemeJson::scheme)?.elements?.map { it.name })
        assertEquals(state, set?.withSetting("scheme:a=null"))
        assertNull(state.withSetting("scheme:a={"))
        assertNull(state.withSetting("scheme:={}"))
    }
}
