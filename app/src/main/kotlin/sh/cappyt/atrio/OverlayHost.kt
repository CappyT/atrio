package sh.cappyt.atrio

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sh.cappyt.atrio.capture.RecordState
import sh.cappyt.atrio.capture.Recorder
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.RunRequest
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.DeviceReadings
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.device.VendorSettings
import sh.cappyt.atrio.device.Volume
import sh.cappyt.atrio.feedback.Feedback
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.overlay.OverlayEffect
import sh.cappyt.atrio.overlay.OverlayPanel
import sh.cappyt.atrio.overlay.OverlayState
import sh.cappyt.atrio.overlay.SessionRow
import sh.cappyt.atrio.overlay.handleOverlay
import sh.cappyt.atrio.panel.PanelHost
import sh.cappyt.atrio.store.HubStore

/**
 * The host of the Device Panel in the Overlay, as [Hub] is for the home screen. Its parts run only while the Overlay
 * is open, except the readings while the bar window shows. [requestClose] asks the service to close the Overlay.
 * [openDevicePage] closes it and shows the Device Page of the Hub. [runRow] runs a row of the session panel, the close included. [recorder] gives the time of the recording.
 */
class OverlayHost(
    context: Context,
    private val store: HubStore,
    private val message: MessageTimer,
    private val scope: CoroutineScope,
    private val requestClose: () -> Unit,
    private val openDevicePage: () -> Unit,
    private val runRow: (SessionRow) -> Unit,
    recorder: Recorder,
) : PanelHost, AutoCloseable {
    private val appContext = context.applicationContext
    private val vendor = VendorSettings(appContext.contentResolver)
    private val deviceReadings = DeviceReadings(appContext, vendor, scope, readRoot = ProcessWide.readRoot::run)
    private val commandTiles = ProcessWide.commandTiles(appContext)
    private val feedback = Feedback(appContext, store.sounds, store.haptics)
    private val overlayOpen = MutableStateFlow(false)
    private var handler: ((Action) -> Outcome)? = null
    private var barShown = false
    private var messages: Job? = null

    override val readings: StateFlow<DeviceState> = deviceReadings.state
    override val functions = DeviceFunctions(ProcessWide.root::run, vendor, highestRefreshRate(appContext), scope)
    override val volume = Volume(appContext)
    override val performanceBar: StateFlow<Boolean> = store.performanceBar(scope)

    override fun setPerformanceBar(on: Boolean) = store.setPerformanceBar(on)

    override val tiles: StateFlow<List<CommandTile>> = commandTiles.tiles
    override val runningTile: StateFlow<Int?> = commandTiles.runningId

    @OptIn(ExperimentalCoroutinesApi::class)
    override val volumeLevel: StateFlow<Int> = overlayOpen
        .flatMapLatest { if (it) volume.changes() else emptyFlow() }
        .stateIn(scope, SharingStarted.Eagerly, volume.read())

    /** The recorded time in milliseconds while a recording runs, else null. */
    val recordedMillis: StateFlow<Long?> = recorder.state
        .map { (it as? RecordState.Recording)?.recordedMillis }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** The focus of the two panels. */
    var state by mutableStateOf(OverlayState())
        private set

    /** False from the close until the next open: the screen plays its close while its window stays. */
    var isOpen by mutableStateOf(false)
        private set

    var appLabel by mutableStateOf("")
        private set

    fun onOverlayOpened(label: String) {
        state = OverlayState()
        appLabel = label
        isOpen = true
        overlayOpen.value = true
        feedback.pageOpen()
        functions.start()
        syncReadings()
        messages = scope.launch {
            launch { functions.failedWrites.collect { name -> failedWriteText(name)?.let { say(appContext.getString(it)) } } }
            launch {
                commandTiles.events.collect {
                    val text = runMessage(it)
                    say(appContext.getString(text.res, *text.args.toTypedArray()))
                }
            }
        }
    }

    fun onOverlayClosed() {
        if (!isOpen) return
        isOpen = false
        overlayOpen.value = false
        messages?.cancel()
        messages = null
        functions.stop()
        syncReadings()
    }

    /** The tracks of the sounds build while the Home press waits for the Overlay, so the open sound is ready. */
    fun acquireFeedback() = feedback.acquire()

    fun releaseFeedback() = feedback.release()

    /** The bar window shows or goes. The bar readings run while it shows. */
    fun setBarShown(shown: Boolean) {
        barShown = shown
        syncReadings()
    }

    /** Runs [action] as a key press: the focus rules of [handleOverlay], the feedback and the effect. */
    fun act(action: Action) {
        if (!isOpen) return
        val handled = handleOverlay(action, state, { handler?.invoke(it) ?: Outcome.NotHandled })
        state = handled.state
        report(handled.outcome)
        when (val effect = handled.effect) {
            null -> Unit
            OverlayEffect.Close -> requestClose()
            OverlayEffect.CloseAndOpenDevicePage -> openDevicePage()
            is OverlayEffect.Run -> runRow(effect.row)
        }
    }

    /** A tap on a row of the session panel. */
    fun tap(row: SessionRow) {
        if (!isOpen) return
        state = state.copy(panel = OverlayPanel.Session, row = row)
        report(if (row == SessionRow.Resume) Outcome.Closed else Outcome.Confirmed)
        runRow(row)
    }

    /** A tap on the veil outside the two panels. */
    fun tapOutside() {
        if (!isOpen) return
        report(Outcome.Closed)
        requestClose()
    }

    override fun report(outcome: Outcome) = feedback.play(outcome)

    override fun say(text: String) = message.say(text)

    override fun runTile(id: Int): RunRequest = commandTiles.run(id).also {
        if (it == RunRequest.OtherRuns) say(appContext.getString(R.string.hub_command_other_runs))
    }

    @Composable
    override fun PanelActionHandler(handler: (Action) -> Outcome) {
        val latest = rememberUpdatedState(handler)
        DisposableEffect(Unit) {
            val mine: (Action) -> Outcome = { latest.value(it) }
            this@OverlayHost.handler = mine
            onDispose { if (this@OverlayHost.handler === mine) this@OverlayHost.handler = null }
        }
    }

    @Composable
    override fun legendEntry(action: Action, text: String): LegendEntry = legendEntryFor(action, text) { act(action) }

    override fun close() {
        onOverlayClosed()
        setBarShown(false)
        feedback.close()
    }

    private fun syncReadings() {
        deviceReadings.sync(isOpen, barShown)
    }
}
