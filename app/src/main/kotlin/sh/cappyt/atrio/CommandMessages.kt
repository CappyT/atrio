package sh.cappyt.atrio

import androidx.annotation.StringRes
import sh.cappyt.atrio.commands.RunEvent
import sh.cappyt.atrio.commands.RunResult

class MessageText(@StringRes val res: Int, val args: List<Any>) {
    override fun equals(other: Any?) = other is MessageText && res == other.res && args == other.args

    override fun hashCode() = 31 * res + args.hashCode()
}

/** The message of the result of a Command Tile run. */
fun runMessage(event: RunEvent): MessageText = when (val result = event.result) {
    RunResult.Done -> MessageText(R.string.hub_command_done, listOf(event.name))
    is RunResult.Failed -> MessageText(R.string.hub_command_failed, listOf(event.name, result.exitCode))
    RunResult.Long -> MessageText(R.string.hub_command_long, listOf(event.name))
    RunResult.Unstarted -> MessageText(R.string.hub_command_unstarted, listOf(event.name))
}
