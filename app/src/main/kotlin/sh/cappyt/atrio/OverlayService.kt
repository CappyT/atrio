package sh.cappyt.atrio

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import android.view.KeyEvent
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import java.time.LocalDateTime
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import sh.cappyt.atrio.capture.RecordState
import sh.cappyt.atrio.capture.Recorder
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.HomeHandover
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSettings
import sh.cappyt.atrio.driver.MouseSettings
import sh.cappyt.atrio.driver.VideoRules
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.overlay.ACTION_DEVICE_PAGE
import sh.cappyt.atrio.overlay.Foreground
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.overlay.FrontApp
import sh.cappyt.atrio.overlay.HomePress
import sh.cappyt.atrio.overlay.TopTaskCommand
import sh.cappyt.atrio.overlay.TopTaskLimitMillis
import sh.cappyt.atrio.overlay.topActivity
import sh.cappyt.atrio.overlay.topTaskId
import sh.cappyt.atrio.profiles.ProfileEvent
import sh.cappyt.atrio.root.RootResult

private const val KEYCODE_MOVE_HOME = 122
private const val TAKE_TRIES = 3
private const val OVERLAY_GONE_LIMIT_MILLIS = 1_000L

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
        private val recorder = Recorder.get(this@OverlayService)
        private val overlayPresent = MutableStateFlow(false)
        private val sessions = SessionRunner(
            scope = scope,
            front = { front },
            closeOverlay = controller::close,
            isRecording = { recorder.state.value is RecordState.Recording },
            startRecording = ::startRecording,
            stopRecording = recorder::stop,
            screenshot = ::screenshot,
            closeApp = ::closeFront,
        )
        private val host = OverlayHost(
            this@OverlayService, store, message, work, controller::close, ::openDevicePage, { sessions.run(it) }, recorder,
        )
        private val input = InputAdapter(scope, SystemClock::uptimeMillis, host::act)
        private val windows = OverlayWindows(this@OverlayService, host, input, ::overlayGone)
        private val handover = ProcessWide.homeHandover(this@OverlayService)
        private val profiles = ProcessWide.profileDriver(this@OverlayService)
        private val schemes = ProcessWide.schemeDriver(this@OverlayService)
        private val hardware = ProcessWide.hardwareDriver(this@OverlayService)
        private val vendorInstalled = ProcessWide.vendorInstalled(this@OverlayService)

        // The game holds the window, so there is no window flag to set.
        @Suppress("DEPRECATION")
        private val screenLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, "atrio:awake").apply { setReferenceCounted(false) }
        private val unlocked = MutableStateFlow(false)
        private val profileFronts = Channel<ProfileEvent.Front>(Channel.UNLIMITED)
        private val frontEvents = FrontEvents(
            isLive = { ProcessWide.pendingReturn.live.value },
            endLive = ProcessWide.pendingReturn::endLive,
            emit = { profileFronts.trySend(it) },
        )
        private val screen = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                // A wake soon after a timeout shows no lock screen, and then no USER_PRESENT comes.
                if (intent.action == Intent.ACTION_SCREEN_ON && keyguard.isKeyguardLocked) return
                val on = intent.action != Intent.ACTION_SCREEN_OFF
                unlocked.value = on
                if (on) controller.setUnlocked(true) else controller.screenOff()
            }
        }
        private var stopped = false
        private var devicePage: Job? = null

        fun start() {
            val power = getSystemService(PowerManager::class.java)
            unlocked.value = power.isInteractive && !keyguard.isKeyguardLocked
            controller.setUnlocked(unlocked.value)
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            // The actions are protected broadcasts. SystemUI, not the system, sends USER_PRESENT: a receiver that is not
            // exported would skip it (measured).
            ContextCompat.registerReceiver(this@OverlayService, screen, filter, ContextCompat.RECEIVER_EXPORTED)
            scope.launch {
                store.state.map { it.readingsOverApps }.distinctUntilChanged().collect(controller::setReadingsOverApps)
            }
            scope.launch { message.text.collect(windows::showMessage) }
            scope.launch { ProcessWide.pendingReturn.live.collect(frontEvents::onLive) }
            hardware.attach { notice -> message.say(getString(noticeText(notice))) }
            profiles.attach(profileFronts.receiveAsFlow()) { message.say(it) }
            ProcessWide.gameAssistant(this@OverlayService).refresh()
            schemes.attach(
                front = profiles.front,
                overlayPresent = overlayPresent,
                unlocked = unlocked,
                mouseMode = combine(vendor.observeInt(VendorKeys.MouseMode), vendorInstalled) { on, there -> on == 1 && there != false },
                mouse = mouseSettings(),
                say = { message.say(it) },
            )
            val stored = store.state.value
            val mouseOn = isOn(vendor.read(VendorKeys.Mouse))
            if (stored.profileState != null || stored.schemes.isNotEmpty() || mouseOn) scope.launch { readFirstFront() }
            scope.launch {
                combine(
                    vendor.observeInt(VendorKeys.ForceLandscape), vendor.observeInt(VendorKeys.LandscapeOnVideo), hardware.display, vendorInstalled,
                ) { forced, onVideo, connected, there -> there == false && VideoRules.landscape(forced, onVideo, connected) }
                    .distinctUntilChanged().collect(windows::forceLandscape)
            }
            work.launch { ProcessWide.equalizer(this@OverlayService).run() }
            work.launch { ScreenKeeper(vendor, ::holdScreen, { turnOff(VendorKeys.KeepAwake) }, ClockLimits::bootId).run(unlocked) }
            work.launch { endMouseWithVendor() }
            scope.launch {
                recorder.events.collect { event ->
                    recordMessage(event)?.let { message.say(getString(it)) }
                }
            }
            work.launch { recorder.deletePending() }
            work.launch {
                ClockKeeper(vendor, ::readNode, { ProcessWide.root.run(it, 5.seconds) }, ClockLimits::bootId).run(unlocked)
            }
            work.launch {
                takeProtection()
                vendor.observeInt(VendorKeys.HomeProtection).collect { if (it == 1) takeProtection() }
            }
        }

        /** Whether a key that a restart ends is on. */
        private fun isOn(text: String?): Boolean = ClockLimits.read(text, ClockLimits.bootId()) == 1

        /** Repeats until the Root Helper did it. A newer state cancels it. */
        private suspend fun turnOff(key: String) {
            while ((ProcessWide.root.run("settings put system $key 0", 5.seconds) as? RootResult.Output)?.exitCode != 0) delay(2.seconds)
        }

        /** The mouse mode of Atrio, or null while it is off or Handheld Settings is installed. */
        private fun mouseSettings() = combine(
            vendor.observe(VendorKeys.Mouse), vendor.observe(VendorKeys.MouseSpeed), vendor.observe(VendorKeys.MouseScroll),
            vendor.observe(VendorKeys.MouseStick), vendorInstalled,
        ) { on, speed, scroll, stick, there -> MouseSettings.of(speed, scroll, stick).takeIf { there == false && isOn(on) } }

        /** The mouse mode must not wait for the day when Game Assistant or Handheld Settings goes away again. */
        private suspend fun endMouseWithVendor() {
            val assistant = ProcessWide.gameAssistant(this@OverlayService).state
            combine(vendor.observe(VendorKeys.Mouse), assistant, vendorInstalled) { on, game, there ->
                (game == true || there == true) && isOn(on)
            }.distinctUntilChanged().collectLatest { if (it) turnOff(VendorKeys.Mouse) }
        }

        // The keeper releases it at a screen off, at the key and at its stop.
        @SuppressLint("WakelockTimeout")
        private fun holdScreen(on: Boolean) = if (on) screenLock.acquire() else screenLock.release()

        fun stop() {
            if (stopped) return
            stopped = true
            unregisterReceiver(screen)
            main.removeCallbacks(longPress)
            controller.stop()
            windows.removeAll()
            host.close()
            hardware.detach()
            schemes.detach()
            profiles.detach()
            profileFronts.close()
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
                val current = front
                val inFront = current is Front.App
                main.post {
                    controller.setAppInFront(inFront)
                    frontEvents.onFront(current)
                }
            }
        }

        /** A restart with a profile active has no window event yet: one read of the top activity gives the first front. */
        private suspend fun readFirstFront() {
            val top = topActivity(readTop()) ?: return
            frontHandler.post {
                val first = FrontApp(activities::isActivity, activities::label)
                first.onWindowState(top.packageName, top.className)
                main.post { frontEvents.onInitial(first.front) }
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

        override fun acquireFeedback() = host.acquireFeedback()

        override fun releaseFeedback() = host.releaseFeedback()

        override fun reportClose() = host.report(Outcome.Closed)

        override fun addOverlayWindow() {
            host.onOverlayOpened((front as? Front.App)?.label.orEmpty())
            overlayPresent.value = true
            // The pause comes before the window: the file ends at the open and holds no frame of the Overlay.
            recorder.setPaused(true)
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

        /**
         * Reads the task of the app while the Overlay still holds the focus, closes the Overlay and shows the Device Page.
         * A press while the read runs changes nothing.
         */
        private fun openDevicePage() {
            if (devicePage?.isActive == true) return
            val app = front as? Front.App
            devicePage = scope.launch {
                val taskId = app?.let { topTaskId(readTop(), it.packageName) }
                if (!controller.overlayOpen) return@launch
                controller.close()
                val component = app?.let { launcherComponent(it.packageName) }
                ProcessWide.pendingReturn.set(component, taskId)
                startActivity(
                    Intent(this@OverlayService, HomeActivity::class.java)
                        .setAction(ACTION_DEVICE_PAGE)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }

        private suspend fun readTop(): String {
            val result = ProcessWide.root.run(TopTaskCommand, TopTaskLimitMillis.milliseconds)
            return (result as? RootResult.Output)?.lines?.joinToString("\n").orEmpty()
        }

        private fun launcherComponent(packageName: String): String? =
            packageManager.getLaunchIntentForPackage(packageName)?.component?.let { it.packageName + "/" + it.className }

        /** The Overlay window is gone: its close and its focus hold are over, so a recording runs again. */
        private fun overlayGone() {
            overlayPresent.value = false
            controller.overlayGone()
            if (!controller.overlayOpen) recorder.setPaused(false)
        }

        private fun startRecording() {
            recorder.start()
            if (overlayPresent.value) recorder.setPaused(true)
        }

        private suspend fun screenshot(app: Front.App) {
            if (withTimeoutOrNull(OVERLAY_GONE_LIMIT_MILLIS) { overlayPresent.first { !it } } == null) windows.removeOverlay()
            val name = screenshotName(LocalDateTime.now(), app.packageName)
            val saved = screenshotRun(
                hide = {
                    windows.removeBar()
                    windows.showMessage(null)
                },
                show = {
                    if (controller.barShown) windows.addBar()
                    windows.showMessage(message.text.value)
                },
                capture = ::capture,
                save = { shot ->
                    withContext(Dispatchers.IO) { saveScreenshot(contentResolver, shot, name) }.also { shot.recycle() }
                },
            )
            if (!saved) message.say(getString(R.string.overlay_screenshot_failed))
        }

        private suspend fun capture(): Bitmap? = suspendCancellableCoroutine { continuation ->
            val callback = object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    val buffer = result.hardwareBuffer
                    val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    val copy = hardware?.copy(Bitmap.Config.ARGB_8888, false)
                    hardware?.recycle()
                    buffer.close()
                    continuation.resume(copy)
                }

                override fun onFailure(errorCode: Int) = continuation.resume(null)
            }
            takeScreenshot(Display.DEFAULT_DISPLAY, ContextCompat.getMainExecutor(this@OverlayService), callback)
        }

        private suspend fun closeFront(app: Front.App) = closeApp(
            app = app,
            runRoot = ProcessWide.root::run,
            goHome = ::goHome,
            notClosed = { label -> message.say(getString(R.string.overlay_not_closed, label)) },
        )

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

@StringRes
private fun noticeText(notice: DriverNotice): Int = when (notice) {
    DriverNotice.SwapNoSpace -> R.string.parity_swap_no_space
    DriverNotice.SwapFailed -> R.string.parity_swap_failed
    DriverNotice.SwapBusy -> R.string.parity_swap_busy
}
