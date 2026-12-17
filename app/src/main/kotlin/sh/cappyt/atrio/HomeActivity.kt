package sh.cappyt.atrio

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.time.LocalDateTime
import sh.cappyt.atrio.home.HomeScreen
import sh.cappyt.atrio.library.LibraryPage
import sh.cappyt.atrio.settings.SettingsPage

class HomeActivity : ComponentActivity() {
    private val pages = PageStack()
    private val wallClock = { LocalDateTime.now() }
    private lateinit var hub: Hub

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hub = Hub(pages, wallClock)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // No Backdrop mode exists yet: always show the system wallpaper.
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        handle(intent)
        setContent { Content(hub) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        DebugOptions.logKey(event)
        return super.dispatchKeyEvent(event)
    }

    private fun handle(intent: Intent) {
        if (intent.hasCategory(Intent.CATEGORY_HOME)) pages.reset()
        hub.clock = DebugOptions.clock(intent) ?: wallClock
        DebugOptions.startPage(intent)?.takeIf { it != Page.Home }?.let(pages::push)
    }
}

@Composable
private fun Content(hub: Hub) {
    val holder = rememberSaveableStateHolder()
    BackHandler { hub.pages.pop() }
    val page = hub.pages.top
    val known = remember { mutableSetOf<Int>() }
    val live = hub.pages.ids.toSet()
    SideEffect {
        (known - live).forEach(holder::removeState)
        known.clear()
        known.addAll(live)
    }
    holder.SaveableStateProvider(hub.pages.topId) {
        when (page) {
            Page.Home -> HomeScreen(hub)
            Page.Library -> LibraryPage(hub)
            Page.Settings -> SettingsPage(hub)
        }
    }
}
