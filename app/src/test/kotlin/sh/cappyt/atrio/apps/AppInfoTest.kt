package sh.cappyt.atrio.apps

import kotlin.test.Test
import kotlin.test.assertEquals

class AppInfoTest {
    @Test
    fun theDetailsPageIsOfThePackageOfTheComponent() {
        assertEquals("com.example.app", appInfoPackage("com.example.app/com.example.app.Main"))
        assertEquals("sh.cappyt.atrio", appInfoPackage("sh.cappyt.atrio/sh.cappyt.atrio.HomeActivity"))
    }

    @Test
    fun aTextWithNoSlashIsThePackage() {
        assertEquals("com.example.app", appInfoPackage("com.example.app"))
    }
}
