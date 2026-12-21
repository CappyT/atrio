package sh.cappyt.atrio

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sh.cappyt.atrio.device.HomeHandover
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSettings
import sh.cappyt.atrio.overlay.Foreground
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.overlay.FrontApp
import sh.cappyt.atrio.overlay.HomePress

private const val KEYCODE_MOVE_HOME = 122
private const val TAKE_TRIES = 3

/**
 * The accessibility service of Atrio. Its key filter takes the Home button over an app, and it draws the Overlay, the
 * bar window and the message window of type `TYPE_ACCESSIBILITY_OVERLAY`. It also moves the Home protection between
 * the vendor key and the store. The rules are in [OverlayController] and [HomeHandover].
 */
class OverlayService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private var live: Live? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        live?.stop()
        live = Live().also { it.start() }
        ProcessWide.overlayConnected.value = true
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val live = live ?: return false
        if (event.keyCode != KeyEvent.KEYCODE_HOME && event.keyCode != KEYCODE_MOVE_HOME) return false
        return live.controller.homeKey(event.action == KeyEvent.ACTION_DOWN, event.eventTime)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString() ?: return
        live?.windowState(packageName, className)
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        stopLive()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopLive()
        super.onDestroy()
    }

    private fun stopLive() {
        live?.stop()
        live = null
        ProcessWide.overlayConnected.value = false
    }

    /** Everything that lives from `onServiceConnected` to `onUnbind`. */
    private inner class Live : OverlaySystem {
        private val store = ProcessWide.store(this@OverlayService)
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val work = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val keyguard = getSystemService(KeyguardManager::class.java)
        private val message = MessageTimer(scope)
        private val frontThread = HandlerThread("atrio-front").apply { start() }
        private val frontHandler = Handler(frontThread.looper)
        private val activities = ActivityCheck(packageManager)
        private val frontApp = FrontApp(activities::isActivity, activities::label)
        private val vendor = VendorSettings(contentResolver)
        private val longPress = Runnable { controller.longPressTimerEnded() }

        @Volatile
        private var front: Front = Front.Nothing
        private var warning: String? = null

        val controller = OverlayController(
            system = this,
            press = HomePress(ViewConfiguration.getLongPressTimeout().toLong()),
            foreground = ::foreground,
            homeProtection = { store.state.value.homeProtection },
            now = SystemClock::uptimeMillis,
        )
        private val host = OverlayHost(this@OverlayService, store, message, work, controller::close)
        private val input = InputAdapter(scope, SystemClock::uptimeMillis, host::act)
        private val windows = OverlayWindows(this@OverlayService, host, input)
        private val handover = HomeHandover(
            readKey = { vendor.readInt(VendorKeys.HomeProtection) },
            runRoot = ProcessWide.root::run,
            homeProtection = { store.state.value.homeProtection },
            setHomeProtection = { value -> store.update { it.copy(homeProtection = value) } },
            enabledServices = {
                Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            },
        )
        private val screen = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_SCREEN_OFF) controller.screenOff() else controller.setUnlocked(true)
            }
        }
        private var stopped = false

        fun start() {
            val power = getSystemService(PowerManager::class.java)
            controller.setUnlocked(power.isInteractive && !keyguard.isKeyguardLocked)
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) }
            // Both actions are protected broadcasts. SystemUI, not the system, sends USER_PRESENT: a receiver that is not
            // exported would skip it (measured).
            ContextCompat.registerReceiver(this@OverlayService, screen, filter, ContextCompat.RECEIVER_EXPORTED)
            scope.launch {
                store.state.map { it.readingsOverApps }.distinctUntilChanged().collect(controller::setReadingsOverApps)
            }
            scope.launch { message.text.collect(windows::showMessage) }
            work.launch {
                takeProtection()
                vendor.observeInt(VendorKeys.HomeProtection).collect { if (it == 1) takeProtection() }
            }
        }

        fun stop() {
            if (stopped) return
            stopped = true
            unregisterReceiver(screen)
            main.removeCallbacks(longPress)
            controller.stop()
            windows.removeAll()
            host.close()
            scope.cancel()
            work.cancel()
            frontThread.quitSafely()
            // A coroutine of its own: the cancel above must not stop the write that gives the protection back.
            CoroutineScope(Dispatchers.Default).launch { handover.giveBack() }
        }

        /** Runs on the thread of the events: the activity check and the label are binder calls. */
        fun windowState(packageName: String, className: String) {
            frontHandler.post {
                frontApp.onWindowState(packageName, className)
                front = frontApp.front
                val inFront = front is Front.App
                main.post { controller.setAppInFront(inFront) }
            }
        }

        private suspend fun takeProtection() {
            repeat(TAKE_TRIES) {
                if (handover.take()) return
                delay(1.seconds)
            }
        }

        private fun foreground(): Foreground = when {
            keyguard.isKeyguardLocked -> Foreground.Lock
            front is Front.Hub -> Foreground.Hub
            front is Front.App -> Foreground.App
            else -> Foreground.Nothing
        }

        override fun addOverlayWindow() {
            host.onOverlayOpened((front as? Front.App)?.label.orEmpty())
            windows.addOverlay()
        }

        override fun fadeOverlayWindow() {
            host.onOverlayClosed()
            main.post { windows.fadeOverlay() }
        }

        override fun removeOverlayWindow() {
            host.onOverlayClosed()
            windows.removeOverlay()
        }

        override fun addBarWindow() {
            host.setBarShown(true)
            windows.addBar()
        }

        override fun removeBarWindow() {
            windows.removeBar()
            host.setBarShown(false)
        }

        override fun goHome() {
            main.post { performGlobalAction(GLOBAL_ACTION_HOME) }
        }

        override fun warnHomeAgain(millis: Long) {
            val text = getString(R.string.overlay_home_again)
            warning = text
            message.say(text, millis.milliseconds)
        }

        override fun clearWarning() {
            if (message.text.value == warning) message.clear()
        }

        override fun startLongPressTimer(millis: Long) {
            main.postDelayed(longPress, millis)
        }

        override fun cancelLongPressTimer() {
            main.removeCallbacks(longPress)
        }
    }
}

/** The activity check and the label of a package, with the answers kept. Only the thread of the events calls it. */
private class ActivityCheck(private val packages: PackageManager) {
    private val known = HashMap<Pair<String, String>, Boolean>()
    private val labels = HashMap<String, String>()

    fun isActivity(packageName: String, className: String): Boolean = known.getOrPut(packageName to className) {
        try {
            packages.getActivityInfo(ComponentName(packageName, className), PackageManager.ComponentInfoFlags.of(0))
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun label(packageName: String): String = labels.getOrPut(packageName) {
        try {
            packages.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0)).loadLabel(packages).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
