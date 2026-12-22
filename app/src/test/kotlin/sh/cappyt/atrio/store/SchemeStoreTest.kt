package sh.cappyt.atrio.store

import kotlin.test.Test
import kotlin.test.assertEquals

class SchemeStoreTest {
    @Test
    fun theSchemesSurviveANewStoreAndARemovalStays() {
        val fake = FakePreferences()
        val schemes = mapOf("com.example" to """{"atrioOn":true}""", "org.other" to "{}")
        HubStore(fake.prefs).updateNow { it.copy(schemes = schemes) }
        assertEquals(schemes, HubStore(fake.prefs).state.value.schemes)
        HubStore(fake.prefs).updateNow { it.copy(schemes = it.schemes - "org.other") }
        assertEquals(setOf("com.example"), HubStore(fake.prefs).state.value.schemes.keys)
    }
}
