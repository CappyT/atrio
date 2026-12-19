package sh.cappyt.atrio.overlay

import kotlin.test.Test
import kotlin.test.assertEquals

class FrontAppTest {
    private val activities = setOf(
        "com.game" to "com.game.MainActivity",
        "com.other" to "com.other.Home",
        "sh.cappyt.atrio" to "sh.cappyt.atrio.HomeActivity",
        "sh.cappyt.atrio" to "sh.cappyt.atrio.capture.CaptureActivity",
        "sh.cappyt.atrio" to "sh.cappyt.atrio.OverlayActivity",
    )
    private val labels = mapOf("com.game" to "Game", "com.other" to "Other")
    private val front = FrontApp({ pkg, cls -> pkg to cls in activities }, { labels.getValue(it) })

    @Test
    fun nothingIsInFrontBeforeTheFirstEvent() {
        assertEquals(Front.Nothing, front.front)
    }

    @Test
    fun anActivityOfAnAppPutsTheAppInFront() {
        front.onWindowState("com.game", "com.game.MainActivity")
        assertEquals(Front.App("com.game", "Game"), front.front)
    }

    @Test
    fun aDialogClassChangesNothing() {
        front.onWindowState("com.game", "com.game.MainActivity")
        front.onWindowState("com.other", "android.app.AlertDialog")
        assertEquals(Front.App("com.game", "Game"), front.front)
    }

    @Test
    fun aDialogClassBeforeTheFirstActivityChangesNothing() {
        front.onWindowState("com.game", "android.app.Dialog")
        assertEquals(Front.Nothing, front.front)
    }

    @Test
    fun theHomeActivityOfAtrioPutsTheHubInFront() {
        front.onWindowState("com.game", "com.game.MainActivity")
        front.onWindowState("sh.cappyt.atrio", "sh.cappyt.atrio.HomeActivity")
        assertEquals(Front.Hub, front.front)
    }

    @Test
    fun theCaptureActivityChangesNothing() {
        front.onWindowState("com.game", "com.game.MainActivity")
        front.onWindowState("sh.cappyt.atrio", "sh.cappyt.atrio.capture.CaptureActivity")
        assertEquals(Front.App("com.game", "Game"), front.front)
    }

    @Test
    fun anotherActivityOfAtrioChangesNothingWhileTheHubIsInFront() {
        front.onWindowState("sh.cappyt.atrio", "sh.cappyt.atrio.HomeActivity")
        front.onWindowState("sh.cappyt.atrio", "sh.cappyt.atrio.OverlayActivity")
        assertEquals(Front.Hub, front.front)
    }

    @Test
    fun aWindowClassOfTheServiceChangesNothing() {
        front.onWindowState("com.game", "com.game.MainActivity")
        front.onWindowState("sh.cappyt.atrio", "android.widget.FrameLayout")
        front.onWindowState("sh.cappyt.atrio", "sh.cappyt.atrio.OverlayService")
        assertEquals(Front.App("com.game", "Game"), front.front)
    }

    @Test
    fun anotherAppReplacesTheFirst() {
        front.onWindowState("com.game", "com.game.MainActivity")
        front.onWindowState("com.other", "com.other.Home")
        assertEquals(Front.App("com.other", "Other"), front.front)
    }

    @Test
    fun theHubIsNotAskedForALabel() {
        val asked = mutableListOf<String>()
        val each = FrontApp({ _, _ -> true }, { asked += it; it })
        each.onWindowState("sh.cappyt.atrio", "sh.cappyt.atrio.HomeActivity")
        assertEquals(emptyList(), asked)
    }
}
