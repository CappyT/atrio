package sh.cappyt.atrio

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.cappyt.atrio.apps.Apps
import sh.cappyt.atrio.backdrop.BackdropState
import sh.cappyt.atrio.backdrop.landscapeColors
import sh.cappyt.atrio.backdrop.landscapePalettes
import sh.cappyt.atrio.backdrop.wallpaperColors
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.CommandTiles
import sh.cappyt.atrio.commands.RunRequest
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.design.Reading
import sh.cappyt.atrio.design.alphaMaskPainter
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.DeviceReadings
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.device.ModeValue
import sh.cappyt.atrio.device.VendorSettings
import sh.cappyt.atrio.device.Volume
import sh.cappyt.atrio.devicepage.Control
import sh.cappyt.atrio.devicepage.DeviceStart
import sh.cappyt.atrio.devicepage.DeviceStartRequest
import sh.cappyt.atrio.devicepage.GyroAccess
import sh.cappyt.atrio.devicepage.Section
import sh.cappyt.atrio.driver.PanelRules
import sh.cappyt.atrio.feedback.Feedback
import sh.cappyt.atrio.icons.DeviceIconSources
import sh.cappyt.atrio.icons.IconResolver
import sh.cappyt.atrio.icons.MASK_SIZE
import sh.cappyt.atrio.icons.OwnerImages
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.overlay.LiveReturnGuard
import sh.cappyt.atrio.overlay.ReturnStep
import sh.cappyt.atrio.overlay.ReturnTarget
import sh.cappyt.atrio.panel.PanelHost
import sh.cappyt.atrio.profiles.AppProfile
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.profiles.ProfileEditorTexts
import sh.cappyt.atrio.profiles.ProfileValue
import sh.cappyt.atrio.setup.OverlaySetup
import sh.cappyt.atrio.setup.homeSetup

/** The value of `navigation_mode` for the gestures. */
private const val GESTURES = 2

/** The id of the stack entry whose page is composing. The activity provides it, and [Hub.ActionHandler] reads it. */
internal val LocalPageId = compositionLocalOf { -1 }

/**
 * The shared objects of the app and the wiring between them. The activity builds it in `onCreate` and closes it in
 * `onDestroy`. A page reaches every shared object through it.
 */
class Hub(context: Context, val pages: PageStack, clock: () -> LocalDateTime) : AutoCloseable, PanelHost {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val clockFlow = MutableStateFlow(clock)
    private val resumed = MutableStateFlow(false)
    private val vendor = VendorSettings(appContext.contentResolver)

    var clock: () -> LocalDateTime = clock
        set(value) {
            field = value
            clockFlow.value = value
        }

    val store = ProcessWide.store(appContext)

    private var iconPack by mutableStateOf(store.state.value.iconPack)
    private var iconEpoch by mutableIntStateOf(0)

    val ownerImages = OwnerImages(appContext.resources, appContext.filesDir, ::iconsChanged)
    val icons = IconResolver(DeviceIconSources(appContext, ownerImages))

    // After the icons: the first app list can report a rename, which moves an owner image.
    val apps = Apps(
        appContext,
        store,
        onRenamed = { from, to -> ownerImages.move(from, to) },
        onRemoved = { components -> components.forEach { ownerImages.remove(it) } },
    )
    val root = ProcessWide.root
    val setup = homeSetup(appContext, store, root)
    val handover = ProcessWide.homeHandover(appContext)
    val overlaySetup = OverlaySetup(
        scope = ProcessWide.scope,
        runRoot = root::run,
        connected = { ProcessWide.overlayConnected.value },
        setupDone = { store.state.value.overlaySetupDone },
        markSetupDone = { store.update { it.copy(overlaySetupDone = true) } },
    )

    private val assistant = ProcessWide.gameAssistant(appContext)

    /** Whether the vendor app Game Assistant is on, or null when it is not installed. */
    val gameAssistant: StateFlow<Boolean?> = assistant.state

    fun refreshGameAssistant() = assistant.refresh()

    /** The vendor apps whose screens do not open: not installed for this user, or off. */
    fun missingVendorApps(): Set<String> = setOf(HardwareDriver.HANDHELD_SETTINGS, GAME_ASSISTANT, FACTORY_TEST)
        .filterTo(mutableSetOf()) { packageInfo(appContext.packageManager, it)?.enabled != true }

    /** The rows that do nothing here: no node on this panel, or no bar because Android has no gesture navigation. */
    fun missingControls(): Set<Control> = buildSet {
        if (!File(PanelRules.ULTRA_BLACK).exists()) add(Control.UltraBlack)
        if (Settings.Secure.getInt(appContext.contentResolver, "navigation_mode", 0) != GESTURES) add(Control.HideHomeBar)
    }

    /** Whether the driver of Atrio owns the hardware: Handheld Settings is not installed. */
    val driverWorks: StateFlow<Boolean> = ProcessWide.vendorInstalled(appContext).let { vendor ->
        vendor.map { it == false }.stateIn(scope, SharingStarted.Eagerly, vendor.value == false)
    }

    override val mouseUsable: StateFlow<Boolean> = ProcessWide.mouseUsable(appContext)

    /** True while the equalizer is on and another app holds the sound. */
    val equalizerHeld: StateFlow<Boolean> = ProcessWide.equalizer(appContext).heldByAnother

    /** The gyroscope of the Controller Driver. Its calls wait for the driver, so they stay off the main thread. */
    val gyro: GyroAccess = ProcessWide.hardwareDriver(appContext).let { driver ->
        GyroControl(driver::gyro, driver::setGyro, CoroutineScope(scope.coroutineContext + Dispatchers.IO)) {
            say(appContext.getString(R.string.parity_not_changed))
        }.also { gyro -> scope.launch { driver.controller.collect { gyro.refresh() } } }
    }

    /** Returns whether the system reports the asked state. It runs to its end also when the page is gone. */
    suspend fun switchGameAssistant(on: Boolean): Boolean =
        ProcessWide.scope.async { ProcessWide.switchGameAssistant(appContext, on) }.await()

    /** True while the Overlay service is connected. */
    val overlayConnected: StateFlow<Boolean> = ProcessWide.overlayConnected

    private val deviceReadings = DeviceReadings(appContext, vendor, scope)

    /** The device readings. They run only while the activity is resumed and a page that shows them is in front. */
    override val readings: StateFlow<DeviceState> = deviceReadings.state

    /** The Device Functions. They read and follow the settings only while a surface with Device Functions is in front. */
    override val functions = DeviceFunctions(root::run, vendor, highestRefreshRate(appContext), scope)

    override val volume = Volume(appContext)

    /** The Command Tiles of the process: the store and the runner. A run goes on when the activity is gone. */
    val commandTiles: CommandTiles = ProcessWide.commandTiles(appContext)

    override val performanceBar: StateFlow<Boolean> = store.performanceBar(scope)

    override fun setPerformanceBar(on: Boolean) = store.setPerformanceBar(on)

    override val tiles: StateFlow<List<CommandTile>> = commandTiles.tiles

    override val runningTile: StateFlow<Int?> = commandTiles.runningId

    internal val panel = PanelLayer(pages)

    /** True while the activity is resumed and a surface with Device Functions is in front. */
    private val functionsOn = combine(resumed, snapshotFlow { pages.top }, snapshotFlow { panel.open }, ::functionsActive)
        .distinctUntilChanged()

    /**
     * The media volume. The receiver of the broadcast lives only while [functionsOn] is true, so a panel that is still
     * drawn under another app keeps none. The value is the last one that the Hub read: the first emission of a new
     * receiver brings the current one.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override val volumeLevel: StateFlow<Int> = functionsOn
        .flatMapLatest { if (it) volume.changes() else emptyFlow() }
        .stateIn(scope, SharingStarted.Eagerly, volume.read())

    /** The state "Device Panel open". The home screen and the Library hide their legend while it is true. */
    val panelOpen: Boolean get() = panel.open

    /**
     * True while a row of the Device Page has the text focus. The activity then gives each key event to the text field
     * and runs no stick driver. The page in front sets it, and the Hub clears it when the page in front changes.
     */
    var textFocus by mutableStateOf(false)
        private set

    @OptIn(ExperimentalCoroutinesApi::class)
    internal val palettes = clockFlow.flatMapLatest { landscapePalettes(it) }

    // One read for each start of the activity, off the main thread, shared by every reader of the colours.
    private val systemColors = wallpaperColors(appContext)
        .flowOn(Dispatchers.IO)
        .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 1)

    internal val backdrop = BackdropState(store.backdrop, systemColors, landscapeColors(palettes))

    internal val message = MessageTimer(scope)

    private val feedback = Feedback(appContext, store.sounds, store.haptics)
    private val router = ActionRouter(pages, ::report, DebugOptions::logAction, panel)
    private val returnTarget = ReturnTarget(ProcessWide.pendingReturn::endLive)
    private val liveGuard = LiveReturnGuard(ProcessWide.scope, ProcessWide.pendingReturn.live, ProcessWide.pendingReturn::endLive)
    private val deviceStart = DeviceStart()

    init {
        scope.launch {
            combine(resumed, snapshotFlow { pages.top }, ::readingsActive)
                .distinctUntilChanged()
                .collect { if (it) deviceReadings.start() else deviceReadings.stop() }
        }
        scope.launch {
            functionsOn.collect {
                if (it) functions.start() else functions.stop()
                deviceReadings.setFunctionReadings(it)
            }
        }
        scope.launch {
            functions.failedWrites.collect { name -> failedWriteText(name)?.let { say(appContext.getString(it)) } }
        }
        scope.launch {
            commandTiles.events.collect {
                val text = runMessage(it)
                say(appContext.getString(text.res, *text.args.toTypedArray()))
            }
        }
        scope.launch { store.iconPack.collect { iconPack = it } }
        // An app update can bring a new icon, and a removed icon pack must leave the screen.
        scope.launch { apps.revision.drop(1).collect { iconsChanged() } }
    }

    internal fun resume() {
        resumed.value = true
        feedback.acquire()
    }

    internal fun pause() {
        resumed.value = false
        feedback.release()
    }

    /** Runs [action] as a key press does, and plays the feedback of its outcome. A tap on a legend entry calls it. */
    fun act(action: Action) {
        router.act(action)
        returnFrom(returnTarget.after(action, pages.ids))
    }

    /** Plays the feedback of an outcome that came from a touch. */
    override fun report(outcome: Outcome) = feedback.play(outcome)

    /** Shows [text] at the bottom left for 4 s. It replaces the message on the screen. */
    override fun say(text: String) = message.say(text)

    override fun runTile(id: Int): RunRequest = commandTiles.run(id).also {
        if (it == RunRequest.OtherRuns) say(appContext.getString(R.string.hub_command_other_runs))
    }

    fun closePanel() = panel.close()

    /** Opens the Device Panel for the debug option `atrio.panel`. It opens over the home screen or the Library only. */
    internal fun openPanel(): Boolean = panel.show()

    /** A `HOME` intent closes the panel, resets the stack and clears the return target. */
    internal fun homeIntent() {
        returnTarget.clear()
        panel.onHomeIntent()
    }

    /**
     * Shows the Device Page over the home screen for the Overlay. `Back` on that page brings the app back: its task
     * [taskId] when the Overlay could read it, else its launcher [component].
     */
    internal fun openDevicePage(component: String?, taskId: Int?) {
        panel.close()
        pages.reset()
        pages.push(Page.Device)
        returnTarget.set(pages.topId, component, taskId)
    }

    /** Pushes the Device Page. It opens on [section], and on the editor of [packageName] for the section of the app profiles. */
    fun openDeviceSection(section: Section, packageName: String) {
        deviceStart.set(section, packageName)
        pages.push(Page.Device)
    }

    /** Opens the editor of the App Profile of [packageName] in the Device Page. */
    fun openAppProfile(packageName: String) = openDeviceSection(Section.AppProfiles, packageName)

    /** The start request of the Device Page. The page takes it once: a new activity of the Hub has none. */
    fun takeDeviceStart(): DeviceStartRequest? = deviceStart.take()

    /** The choices of each profile value, for the editor. */
    internal fun profileChoices(): Map<ProfileValue, List<Int>> = ProfileHost.choices(appContext)

    /** The texts of the editor of the profile of the app named [appLabel]. */
    internal fun profileTexts(appLabel: String): ProfileEditorTexts = ProfileHost.texts(appContext, appLabel)

    /** The summary of [profile], as the session panel shows it. */
    internal fun profileSummary(profile: AppProfile): String = ProfileHost.summary(appContext, profile)

    /** The profile values that the device holds now, read again, for an editor with no profile. */
    internal fun profileStart(): Map<ProfileValue, Int> = buildMap {
        val controls = mapOf(
            ProfileValue.Performance to functions.performanceMode,
            ProfileValue.FanMode to functions.fanMode,
            ProfileValue.FanSpeed to functions.fanSpeed,
            ProfileValue.RefreshRate to functions.refreshRate,
            ProfileValue.ControllerStyle to functions.controllerStyle,
            ProfileValue.TriggerMode to functions.triggerMode,
            ProfileValue.CpuLimit to functions.cpuLimit,
            ProfileValue.GpuLimit to functions.gpuLimit,
        )
        for ((value, control) in controls) {
            control.refresh()
            control.state.value?.let { put(value, it) }
        }
    }

    /** Stores the profile of [packageName] off the main thread and tells the driver. */
    internal fun saveProfile(packageName: String, profile: AppProfile) {
        ProcessWide.scope.launch(Dispatchers.IO) {
            store.updateNow { it.copy(profiles = it.profiles + (packageName to ProfileCodec.text(profile))) }
            ProcessWide.profileDriver(appContext).edited(packageName)
        }
    }

    /** Removes the profile of [packageName] off the main thread and tells the driver. */
    internal fun removeProfile(packageName: String) {
        ProcessWide.scope.launch(Dispatchers.IO) {
            store.updateNow { it.copy(profiles = it.profiles - packageName) }
            ProcessWide.profileDriver(appContext).edited(packageName)
        }
    }

    /** The activity stopped. The panel closes. */
    internal fun stopped() = panel.onStop()

    /** The page in front calls it when a row gets or loses the text focus. */
    fun holdTextFocus(on: Boolean) {
        textFocus = on
    }

    @Composable
    override fun PanelActionHandler(handler: (Action) -> Outcome) {
        val latest = rememberUpdatedState(handler)
        DisposableEffect(Unit) {
            val unregister = router.registerPanel { latest.value(it) }
            onDispose(unregister)
        }
    }

    /** The page in front registers its handler of actions. It answers each action before the default does. */
    @Composable
    fun ActionHandler(handler: (Action) -> Outcome) {
        val id = LocalPageId.current
        val latest = rememberUpdatedState(handler)
        DisposableEffect(id) {
            val unregister = router.register(id) { latest.value(it) }
            onDispose(unregister)
        }
    }

    /**
     * The painter of the icon of [component], or null while the first one loads. A new icon loads off the main thread
     * and the last painter stays until it is ready. It loads again when the icon pack, an owner image or the app list
     * changes.
     */
    @Composable
    fun appIcon(component: String): Painter? {
        val pack = iconPack
        val epoch = iconEpoch
        var painter by remember(component) { mutableStateOf<Painter?>(null) }
        LaunchedEffect(component, pack, epoch) {
            painter = withContext(Dispatchers.Default) {
                icons.resolve(component, pack)?.let { alphaMaskPainter(it.mask, MASK_SIZE, MASK_SIZE) }
            }
        }
        return painter
    }

    /** The entries of the readings row. A reading that the Hub cannot read has no entry. */
    @Composable
    fun readingsRow(): List<Reading> {
        val state by readings.collectAsState()
        val temperature = rememberVectorPainter(Glyphs.Temp)
        val fan = rememberVectorPainter(Glyphs.Fan)
        val performance = rememberVectorPainter(Glyphs.Bolt)
        val battery = rememberVectorPainter(Glyphs.Battery)
        val charging = rememberVectorPainter(Glyphs.BatteryCharging)
        return buildList {
            state.cpuTemperature?.let { add(Reading(temperature, stringResource(R.string.hub_temperature, wholeDegrees(it)))) }
            state.fanMode?.let { add(Reading(fan, modeText(it, fanModeText(it)))) }
            state.performanceMode?.let { add(Reading(performance, modeText(it, performanceModeText(it)))) }
            state.battery?.let {
                add(Reading(if (it.charging) charging else battery, stringResource(R.string.hub_battery, it.level)))
            }
        }
    }

    /**
     * A legend entry that shows the letter of the key code that [action] uses, in the cap of the kind of that button.
     */
    @Composable
    override fun legendEntry(action: Action, text: String): LegendEntry = legendEntryFor(action, text) { act(action) }

    /** The debug option `atrio.set`. */
    internal fun applyDebugSetting(intent: Intent) = store.update { DebugOptions.setting(intent, it) }

    override fun close() {
        functions.stop()
        deviceReadings.stop()
        scope.cancel()
        feedback.close()
        apps.close()
    }

    private fun returnFrom(step: ReturnStep) {
        when (step) {
            ReturnStep.None -> Unit
            // The task of a game that a Frontend started has no launcher intent: `Apps.start` would add a second instance.
            is ReturnStep.MoveTask -> {
                appContext.getSystemService(ActivityManager::class.java).moveTaskToFront(step.taskId, 0)
                liveGuard.start()
            }
            is ReturnStep.Start -> {
                apps.start(step.component)
                liveGuard.start()
            }
        }
    }

    private fun iconsChanged() {
        icons.invalidate()
        iconEpoch++
    }
}

@Composable
private fun modeText(mode: ModeValue, res: Int?): String = res?.let { stringResource(it) } ?: mode.value.toString()
