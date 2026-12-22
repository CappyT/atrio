package sh.cappyt.atrio

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImportTableTest {
    private val table = mapOf(
        "root" to setOf(),
        "device" to setOf("root"),
        "store" to setOf(),
        "apps" to setOf("store"),
        "icons" to setOf(),
        "design" to setOf(),
        "input" to setOf(),
        "feedback" to setOf(),
        "backdrop" to setOf("design"),
        "setup" to setOf("root", "store"),
        "commands" to setOf("root"),
        "profiles" to setOf("design", "input", "feedback"),
        "panel" to setOf("device", "commands", "design", "input", "feedback"),
        "driver" to setOf("device", "schemes"),
        "schemes" to setOf("design", "input", "profiles"),
        "overlay" to setOf("device", "design", "input", "feedback", "panel", "root", "profiles", "schemes"),
        "capture" to setOf(),
    )
    private val shared = table.keys
    private val pages = setOf("home", "library", "settings", "devicepage")
    private val pageExclusions = mapOf("devicepage" to setOf("panel"))
    private val pageBaseTypes = setOf("Hub", "Page", "PageStack")
    private val generated = setOf("R", "BuildConfig")
    private val prefix = "sh.cappyt.atrio."
    private val importLine = Regex("""^import\s+sh\.cappyt\.atrio\.([A-Za-z0-9_]+)""", RegexOption.MULTILINE)

    private fun violations(sources: Map<String, String>): List<String> = buildList {
        for ((path, text) in sources) {
            val owner = path.substringAfter("sh/cappyt/atrio/", "").substringBeforeLast('/', "")
                .substringBefore('/')
            for (match in importLine.findAll(text)) {
                val first = match.groupValues[1]
                val allowed = when {
                    first in generated -> true
                    first in shared || first in pages -> when {
                        first == owner -> true
                        owner in pages -> first in shared && first !in pageExclusions[owner].orEmpty()
                        owner in shared -> first in table.getValue(owner)
                        else -> true
                    }
                    else -> when {
                        owner in pages -> first in pageBaseTypes
                        owner in shared -> false
                        else -> true
                    }
                }
                if (!allowed) add("$path: ${match.value.trim()}")
            }
        }
    }

    private fun readSources(): Map<String, String> =
        listOf("src/main/kotlin", "src/debug/kotlin", "src/release/kotlin")
            .map(::File).filter { it.isDirectory }
            .flatMap { dir -> dir.walkTopDown().filter { it.extension == "kt" }.toList() }
            .associate { it.invariantSeparatorsPath to it.readText() }

    @Test
    fun sourcesFollowTheImportTable() {
        val sources = readSources()
        assertTrue(sources.isNotEmpty(), "no Kotlin sources found")
        assertEquals(emptyList(), violations(sources))
    }

    @Test
    fun allowedImportsPass() {
        val sources = mapOf(
            "src/main/kotlin/sh/cappyt/atrio/HomeActivity.kt" to "import ${prefix}home.HomeScreen\nimport ${prefix}root.RootShell",
            "src/main/kotlin/sh/cappyt/atrio/device/Readings.kt" to "import ${prefix}root.RootShell\nimport ${prefix}R",
            "src/main/kotlin/sh/cappyt/atrio/library/LibraryPage.kt" to "import ${prefix}Hub\nimport ${prefix}apps.AppList\nimport ${prefix}design.Plate",
            "src/main/kotlin/sh/cappyt/atrio/panel/DevicePanel.kt" to "import ${prefix}device.DeviceFunctions\nimport ${prefix}commands.CommandTile\nimport ${prefix}input.Action",
            "src/main/kotlin/sh/cappyt/atrio/commands/CommandTiles.kt" to "import ${prefix}root.RootResult",
            "src/main/kotlin/sh/cappyt/atrio/devicepage/DevicePage.kt" to "import ${prefix}Hub\nimport ${prefix}commands.CommandTile\nimport ${prefix}device.DeviceFunctions",
            "src/main/kotlin/sh/cappyt/atrio/overlay/OverlayScreen.kt" to "import ${prefix}panel.DevicePanel\nimport ${prefix}design.Sizes\nimport ${prefix}R",
            "src/main/kotlin/sh/cappyt/atrio/capture/Recorder.kt" to "import ${prefix}R",
            "src/main/kotlin/sh/cappyt/atrio/OverlayService.kt" to "import ${prefix}overlay.HomePress\nimport ${prefix}capture.Recorder\nimport ${prefix}store.HubStore",
            "src/main/kotlin/sh/cappyt/atrio/ProfileDriver.kt" to "import ${prefix}profiles.ProfileCodec\nimport ${prefix}device.DeviceFunctions\nimport ${prefix}overlay.Front",
            "src/main/kotlin/sh/cappyt/atrio/profiles/ProfileEditor.kt" to "import ${prefix}design.Sizes\nimport ${prefix}input.Action\nimport ${prefix}R",
            "src/main/kotlin/sh/cappyt/atrio/overlay/SessionPanel.kt" to "import ${prefix}profiles.ProfileSummary",
            "src/main/kotlin/sh/cappyt/atrio/devicepage/DevicePage.kt" to "import ${prefix}profiles.ProfileEditor",
            "src/main/kotlin/sh/cappyt/atrio/library/LibraryPage.kt" to "import ${prefix}profiles.ProfileCodec",
        )
        assertEquals(emptyList(), violations(sources))
    }

    @Test
    fun forbiddenImportsFail() {
        val sources = mapOf(
            "src/main/kotlin/sh/cappyt/atrio/library/LibraryPage.kt" to "import ${prefix}home.HomeScreen",
            "src/main/kotlin/sh/cappyt/atrio/store/Store.kt" to "import ${prefix}Hub",
            "src/main/kotlin/sh/cappyt/atrio/icons/Silhouette.kt" to "import ${prefix}store.Store",
            "src/main/kotlin/sh/cappyt/atrio/home/HomeScreen.kt" to "import ${prefix}HomeActivity",
            "src/main/kotlin/sh/cappyt/atrio/panel/DevicePanel.kt" to "import ${prefix}Hub",
            "src/main/kotlin/sh/cappyt/atrio/panel/PanelHost.kt" to "import ${prefix}PageStack",
            "src/main/kotlin/sh/cappyt/atrio/panel/PanelRows.kt" to "import ${prefix}apps.Apps",
            "src/main/kotlin/sh/cappyt/atrio/commands/CommandTiles.kt" to "import ${prefix}design.Glyphs",
            "src/main/kotlin/sh/cappyt/atrio/devicepage/DevicePage.kt" to "import ${prefix}panel.PanelHost",
            "src/main/kotlin/sh/cappyt/atrio/devicepage/CommandEditor.kt" to "import ${prefix}library.LibraryPage",
        )
        assertEquals(sources.size, violations(sources).size)
    }

    @Test
    fun aFileInOverlayThatImportsCaptureFails() {
        val sources = mapOf("src/main/kotlin/sh/cappyt/atrio/overlay/SessionPanel.kt" to "import ${prefix}capture.RecordState")
        assertEquals(1, violations(sources).size)
    }

    @Test
    fun overlayMayNotImportTheStoreOrABaseType() {
        val sources = mapOf(
            "src/main/kotlin/sh/cappyt/atrio/overlay/OverlayModel.kt" to "import ${prefix}store.HubStore",
            "src/main/kotlin/sh/cappyt/atrio/overlay/OverlayScreen.kt" to "import ${prefix}Hub",
            "src/main/kotlin/sh/cappyt/atrio/overlay/HomePress.kt" to "import ${prefix}commands.CommandTile",
        )
        assertEquals(3, violations(sources).size)
    }

    @Test
    fun aFileInCaptureThatImportsASharedPackageFails() {
        val sources = mapOf("src/main/kotlin/sh/cappyt/atrio/capture/Recorder.kt" to "import ${prefix}root.RootShell")
        assertEquals(1, violations(sources).size)
    }

    @Test
    fun profilesMayNotImportDeviceStoreOrABaseType() {
        val sources = mapOf(
            "src/main/kotlin/sh/cappyt/atrio/profiles/ProfileRules.kt" to "import ${prefix}device.DeviceFunctions",
            "src/main/kotlin/sh/cappyt/atrio/profiles/ProfileCodec.kt" to "import ${prefix}store.HubStore",
            "src/main/kotlin/sh/cappyt/atrio/profiles/ProfileEditor.kt" to "import ${prefix}Hub",
            "src/main/kotlin/sh/cappyt/atrio/profiles/ProfileSummary.kt" to "import ${prefix}overlay.Front",
        )
        assertEquals(4, violations(sources).size)
    }

    @Test
    fun aStoreFileThatImportsProfilesFails() {
        val sources = mapOf("src/main/kotlin/sh/cappyt/atrio/store/HubStore.kt" to "import ${prefix}profiles.ProfileCodec")
        assertEquals(1, violations(sources).size)
    }

    @Test
    fun aBaseTypeInPanelFails() {
        val sources = mapOf("src/main/kotlin/sh/cappyt/atrio/panel/DevicePanel.kt" to "import ${prefix}Hub")
        assertEquals(1, violations(sources).size)
    }
}
