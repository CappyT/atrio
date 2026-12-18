package sh.cappyt.atrio

import android.content.Context
import android.content.Intent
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
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.cappyt.atrio.apps.Apps
import sh.cappyt.atrio.backdrop.BackdropState
import sh.cappyt.atrio.backdrop.landscapeColors
import sh.cappyt.atrio.backdrop.landscapePalettes
import sh.cappyt.atrio.backdrop.wallpaperColors
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.LegendCap
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.design.Reading
import sh.cappyt.atrio.design.alphaMaskPainter
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.CommandTiles
import sh.cappyt.atrio.commands.RunRequest
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.DeviceReadings
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.device.ModeValue
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSettings
import sh.cappyt.atrio.device.Volume
import sh.cappyt.atrio.feedback.Feedback
import sh.cappyt.atrio.icons.DeviceIconSources
import sh.cappyt.atrio.icons.IconResolver
import sh.cappyt.atrio.icons.MASK_SIZE
import sh.cappyt.atrio.icons.OwnerImages
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.ButtonKind
import sh.cappyt.atrio.input.ControllerStyle
import sh.cappyt.atrio.input.KeyMap
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.panel.PanelHost
import sh.cappyt.atrio.setup.homeSetup
import sh.cappyt.atrio.store.HubStore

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

    val store = HubStore.open(appContext)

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

    private val deviceReadings = DeviceReadings(appContext, vendor, scope)

    /** The device readings. They run only while the activity is resumed and a page that shows them is in front. */
    override val readings: StateFlow<DeviceState> = deviceReadings.state

    /** The Device Functions. They read and follow the settings only while a surface with Device Functions is in front. */
    override val functions = DeviceFunctions(root::run, vendor, highestRefreshRate(appContext), scope)

    override val volume = Volume(appContext)

    /** The Command Tiles of the process: the store and the runner. A run goes on when the activity is gone. */
    val commandTiles: CommandTiles = ProcessWide.commandTiles(appContext)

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

    /** The value of `temp_abxy_layout_mode`. It follows the setting while the activity is resumed. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val controllerStyle: StateFlow<Int> = resumed
        .flatMapLatest { if (it) vendor.observeInt(VendorKeys.ControllerStyle) else emptyFlow() }
        .filterNotNull()
        .stateIn(scope, SharingStarted.Eagerly, vendor.readInt(VendorKeys.ControllerStyle) ?: ControllerStyle.RETRO)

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
    }

    /** Plays the feedback of an outcome that came from a touch. */
    override fun report(outcome: Outcome) {
        when (feedbackFor(outcome)) {
            FeedbackCall.FocusMove -> feedback.focusMove()
            FeedbackCall.Confirm -> feedback.confirm()
            FeedbackCall.Back -> feedback.back()
            FeedbackCall.PageOpen -> feedback.pageOpen()
            null -> Unit
        }
    }

    /** Shows [text] at the bottom left for 4 s. It replaces the message on the screen. */
    override fun say(text: String) = message.say(text)

    override fun runTile(id: Int): RunRequest = commandTiles.run(id).also {
        if (it == RunRequest.OtherRuns) say(appContext.getString(R.string.hub_command_other_runs))
    }

    fun closePanel() = panel.close()

    /** Opens the Device Panel for the debug option `atrio.panel`. It opens over the home screen or the Library only. */
    internal fun openPanel(): Boolean = panel.show()

    /** A `HOME` intent closes the panel and resets the stack. */
    internal fun homeIntent() = panel.onHomeIntent()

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
     * A legend entry that shows the letter printed on the button of [action] for the controller style now in use,
     * in the cap of the kind of that button.
     */
    @Composable
    override fun legendEntry(action: Action, text: String): LegendEntry {
        val style by controllerStyle.collectAsState()
        val cap = when (KeyMap.kindFor(action, style)) {
            ButtonKind.LeftShoulder -> LegendCap.BumperLeft
            ButtonKind.RightShoulder -> LegendCap.BumperRight
            ButtonKind.Face, ButtonKind.Start, null -> LegendCap.Round
        }
        return LegendEntry(KeyMap.labelFor(action, style).orEmpty(), text, cap) { act(action) }
    }

    /** The debug option `atrio.set`. */
    internal fun applyDebugSetting(intent: Intent) = store.update { DebugOptions.setting(intent, it) }

    override fun close() {
        functions.stop()
        deviceReadings.stop()
        scope.cancel()
        feedback.close()
        apps.close()
    }

    private fun iconsChanged() {
        icons.invalidate()
        iconEpoch++
    }
}

@Composable
private fun modeText(mode: ModeValue, res: Int?): String = res?.let { stringResource(it) } ?: mode.value.toString()
