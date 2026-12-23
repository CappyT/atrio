package sh.cappyt.atrio

import android.content.Context
import android.provider.Settings
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import sh.cappyt.atrio.commands.CommandTiles
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.HomeHandover
import sh.cappyt.atrio.device.VendorKeys
import sh.cappyt.atrio.device.VendorSettings
import sh.cappyt.atrio.overlay.PendingReturn
import sh.cappyt.atrio.root.RootFolders
import sh.cappyt.atrio.root.RootShell
import sh.cappyt.atrio.schemes.TouchScheme
import sh.cappyt.atrio.store.HubStore

/** An action that runs for the first caller only. */
class Once {
    private val claimed = AtomicBoolean(false)

    fun claim(): Boolean = claimed.compareAndSet(false, true)
}

/**
 * What lives as long as the process, while an activity instance does not: a recreation builds a new [Hub] but sends
 * no second command to the Root Helper and runs the home role steps at start no second time.
 */
internal object ProcessWide {
    /** The client of the Device Functions, the home role steps and the start of a vendor screen. */
    val root: RootShell by lazy { RootShell(folder = RootFolders.Functions) }

    /** The client of the Command Tiles. It has its own slot, so a tile that runs never delays a Device Function. */
    val commandRoot: RootShell by lazy { RootShell(folder = RootFolders.Commands) }

    /** The client of the readings of the bar. A call that hangs holds only its own slot. */
    val readRoot: RootShell by lazy { RootShell(folder = RootFolders.Readings) }

    /** True while the Overlay service is connected. The settings show it. */
    val overlayConnected = MutableStateFlow(false)

    /** A scope that outlives each activity and each page. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var store: HubStore? = null

    /** The one store of the process. The Hub and the service read and write it. The first call opens it with [context]. */
    fun store(context: Context): HubStore = store ?: synchronized(this) {
        store ?: HubStore.open(context).also { store = it }
    }

    @Volatile
    private var tiles: CommandTiles? = null

    /** The store and the runner of the Command Tiles. The first call builds them with [context]. */
    fun commandTiles(context: Context): CommandTiles = tiles ?: synchronized(this) {
        tiles ?: CommandTiles.open(context, scope, commandRoot::runScript).also { tiles = it }
    }

    @Volatile
    private var profiles: ProfileDriver? = null

    /** The one driver of the App Profiles. The service, the Overlay and the Hub reach the same one. */
    fun profileDriver(context: Context): ProfileDriver = profiles ?: synchronized(this) {
        profiles ?: run {
            val app = context.applicationContext
            val functions = DeviceFunctions(root::run, VendorSettings(app.contentResolver), highestRefreshRate(app), scope)
            ProfileDriver(store(app), functions, scope, text = { app.getString(it) }).also { profiles = it }
        }
    }

    @Volatile
    private var assistant: GameAssistant? = null

    /** The vendor app Game Assistant. The first call starts to follow its package. */
    fun gameAssistant(context: Context): GameAssistant = assistant ?: synchronized(this) {
        assistant ?: GameAssistant.open(context, root::run).also { assistant = it }
    }

    @Volatile
    private var schemes: SchemeDriver? = null

    /** The one driver of the Touch Schemes. */
    fun schemeDriver(context: Context): SchemeDriver = schemes ?: synchronized(this) {
        schemes ?: run {
            val app = context.applicationContext
            val vendor = VendorSettings(app.contentResolver)
            SchemeDriver(
                store = store(app),
                client = ControllerClient(app, scope),
                gameAssistant = gameAssistant(app).state,
                scope = scope,
                readMouseMode = { vendor.readInt(VendorKeys.MouseMode) == 1 && vendorInstalled(app).value != false },
                failedText = { app.getString(R.string.scheme_not_applied) },
            ).also { schemes = it }
        }
    }

    @Volatile
    private var vendorState: StateFlow<Boolean?>? = null

    /** Whether Handheld Settings is installed for the user. A disabled one counts: its process runs. */
    fun vendorInstalled(context: Context): StateFlow<Boolean?> = vendorState ?: synchronized(this) {
        vendorState ?: run {
            val app = context.applicationContext
            fun installed() = packageInfo(app.packageManager, HardwareDriver.HANDHELD_SETTINGS) != null
            val state = MutableStateFlow<Boolean?>(null)
            followPackage(app, HardwareDriver.HANDHELD_SETTINGS) { state.value = installed() }
            state.value = installed()
            state.also { vendorState = it }
        }
    }

    @Volatile
    private var mouseState: StateFlow<Boolean>? = null

    /** Whether the mouse mode of Atrio can work: no vendor app owns the buttons. */
    fun mouseUsable(context: Context): StateFlow<Boolean> = mouseState ?: synchronized(this) {
        mouseState ?: run {
            val assistant = gameAssistant(context).state
            val vendor = vendorInstalled(context)
            combine(assistant, vendor) { game, there -> game != true && there == false }
                .stateIn(scope, SharingStarted.Eagerly, assistant.value != true && vendor.value == false)
                .also { mouseState = it }
        }
    }

    @Volatile
    private var equalizer: EqualizerKeeper? = null

    /** The equalizer. The service runs it, and the Device Page reads whether another app holds the sound. */
    fun equalizer(context: Context): EqualizerKeeper = equalizer ?: synchronized(this) {
        equalizer ?: EqualizerKeeper(VendorSettings(context.applicationContext.contentResolver), ::AndroidEqualizer).also { equalizer = it }
    }

    @Volatile
    private var hardware: HardwareDriver? = null

    /** The driver of the hardware. It does nothing while Handheld Settings is installed. */
    fun hardwareDriver(context: Context): HardwareDriver = hardware ?: synchronized(this) {
        hardware ?: run {
            val app = context.applicationContext
            HardwareDriver(
                hardware = AndroidHardware(app),
                keys = VendorSettings(app.contentResolver),
                vendorInstalled = vendorInstalled(app),
                input = ControllerClient(app, scope),
                scope = scope,
                log = { Log.i(DRIVER_TAG, it) },
            ).also { hardware = it }
        }
    }

    /** The unsaved work of the scheme editor by package. Only the main thread reads and writes it. */
    val schemeWork = HashMap<String, TouchScheme>()

    @Volatile
    private var builtIns: BuiltInSchemes? = null

    fun builtInSchemes(context: Context): BuiltInSchemes = builtIns ?: synchronized(this) {
        builtIns ?: BuiltInSchemes.open(context).also { builtIns = it }
    }

    /** Turns Game Assistant on or off. Before it goes on, the driver leaves the empty scheme and stops its sends. */
    suspend fun switchGameAssistant(context: Context, on: Boolean): Boolean {
        val driver = schemeDriver(context)
        if (!on) return gameAssistant(context).set(false)
        driver.handOver()
        return try {
            gameAssistant(context).set(true)
        } finally {
            driver.takeBack()
        }
    }

    /** The Home protection handover. The service and the start of the Hub run the same rules on the same store. */
    fun homeHandover(context: Context): HomeHandover {
        val resolver = context.applicationContext.contentResolver
        val vendor = VendorSettings(resolver)
        val hubStore = store(context)
        return HomeHandover(
            readKey = { vendor.readInt(VendorKeys.HomeProtection) },
            runRoot = root::run,
            homeProtection = { hubStore.state.value.homeProtection },
            setHomeProtection = { value -> hubStore.update { it.copy(homeProtection = value) } },
            enabledServices = { Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) },
        )
    }

    /** The return target that the service sets for the next Device Page. The Hub takes it once. */
    val pendingReturn = PendingReturn()

    val homeSetupAtStart = Once()
}
