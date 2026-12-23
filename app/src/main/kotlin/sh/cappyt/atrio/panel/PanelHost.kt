package sh.cappyt.atrio.panel

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow
import sh.cappyt.atrio.commands.CommandTile
import sh.cappyt.atrio.commands.RunRequest
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.device.Volume
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

/**
 * What the Device Panel needs from its host. The panel imports no base type, so phase 3 can give it another host.
 * The host closes the panel on back and on the secondary action, and opens the Device Page on the options action,
 * when the handler of the panel does not handle them.
 */
interface PanelHost {
    val functions: DeviceFunctions
    val volume: Volume

    /** The media volume index. It follows the system only while a surface with Device Functions is in front. */
    val volumeLevel: StateFlow<Int>
    val readings: StateFlow<DeviceState>

    /** True while the performance bar shows over the apps. */
    val performanceBar: StateFlow<Boolean>

    fun setPerformanceBar(on: Boolean)

    /** False while a vendor app owns the buttons: the mouse mode of Atrio then cannot work. */
    val mouseUsable: StateFlow<Boolean>

    /** The Command Tiles in the order of the owner. */
    val tiles: StateFlow<List<CommandTile>>

    /** The id of the tile that runs, or null. */
    val runningTile: StateFlow<Int?>

    /** Runs the tile on a confirm. [RunRequest.OtherRuns] has shown its message already. */
    fun runTile(id: Int): RunRequest

    /** Registers the handler of the panel for as long as it composes. It answers each action before the default. */
    @Composable
    fun PanelActionHandler(handler: (Action) -> Outcome)

    /** A legend entry with the letter and the cap of the button of [action] for the controller style now in use. */
    @Composable
    fun legendEntry(action: Action, text: String): LegendEntry

    /** Plays the sound and the haptic of an outcome. */
    fun report(outcome: Outcome)

    fun say(text: String)

}
