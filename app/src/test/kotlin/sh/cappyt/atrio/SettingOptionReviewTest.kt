package sh.cappyt.atrio

import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.store.HubState

class SettingOptionReviewTest {
    // `pinned=a.b/.Main, c.d/.Main` stores " c.d/ c.d.Main", a component that names no app.
    @Ignore("review finding 9")
    @Test
    fun aSpaceAfterACommaIsNotPartOfTheComponent() {
        val state = HubState().withSetting("pinned=a.b/.Main, c.d/.Main")
        assertEquals(listOf("a.b/a.b.Main", "c.d/c.d.Main"), state?.pinned)
    }

    @Ignore("review finding 9")
    @Test
    fun aValueWithNoSlashIsNotAComponent() {
        assertNull(HubState().withSetting("pinned=a.b"))
    }

    @Test
    fun anEqualsSignInTheValueStaysInTheValue() {
        assertEquals("pack=1", HubState().withSetting("icon_pack=pack=1")?.iconPack)
    }

    @Test
    fun pinningAHiddenAppTakesItOutOfTheHiddenApps() {
        val state = HubState(hidden = setOf("a.b/a.b.Main")).withSetting("pinned=a.b/.Main")
        assertEquals(listOf("a.b/a.b.Main"), state?.pinned)
        assertEquals(emptySet(), state?.hidden)
    }
}
