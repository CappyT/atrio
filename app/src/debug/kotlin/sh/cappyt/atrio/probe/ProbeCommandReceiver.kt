package sh.cappyt.atrio.probe

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process

/**
 * Commands of the window probes, sent by a script as `am broadcast -n <this class> --es cmd <command> --es arg <value>`.
 * The receiver is protected with `DUMP`, so only the shell and root can send. It runs no root command.
 *
 * - `window-add` with `arg` `overlay` or `bar`: the probe service adds the window.
 * - `window-remove` with `arg` `overlay`, `bar` or `all`.
 * - `service-start` with `arg` a component: the probe service starts the activity in a new task.
 * - `app-start` with `arg` a component: this process starts the activity in a new task, with no service involved.
 * - `launcher-start` with `arg` a component: this process calls `LauncherApps.startMainActivity`, as `Apps.start` does.
 * - `shot-test` with `arg` `overlay` or `bar`: the probe service runs the screenshot test of task 1.3.
 * - `global-shot`: the probe service calls `performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)`.
 * - `task-front` with `arg` a task id: this process calls `ActivityManager.moveTaskToFront` (needs `REORDER_TASKS`).
 */
class ProbeCommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val cmd = intent.getStringExtra("cmd") ?: return
        val arg = intent.getStringExtra("arg") ?: ""
        ProbeLog.event("cmd", "$cmd arg=$arg pid=${Process.myPid()}")
        val service = ProbeService.current
        try {
            when (cmd) {
                "window-add" -> requireNotNull(service) { "no probe service" }.windows.add(arg)
                "window-remove" -> requireNotNull(service) { "no probe service" }.windows.let { if (arg == "all") it.removeAll() else it.remove(arg) }
                "service-start" -> requireNotNull(service) { "no probe service" }.startActivity(newTask(arg))
                "shot-test" -> requireNotNull(service) { "no probe service" }.screenshotTest(arg)
                "global-shot" -> requireNotNull(service) { "no probe service" }.globalScreenshot()
                "app-start" -> context.startActivity(newTask(arg))
                "launcher-start" -> context.getSystemService(LauncherApps::class.java)
                    .startMainActivity(ComponentName.unflattenFromString(arg)!!, Process.myUserHandle(), null, null)
                "task-front" -> context.getSystemService(ActivityManager::class.java).moveTaskToFront(arg.toInt(), 0)
                else -> ProbeLog.event("cmd", "unknown command $cmd")
            }
            ProbeLog.event("cmd", "$cmd returned")
        } catch (e: Exception) {
            ProbeLog.event("cmd", "$cmd failed ${e::class.java.simpleName}: ${e.message}")
        }
    }

    private fun newTask(component: String) =
        Intent(Intent.ACTION_MAIN).setComponent(ComponentName.unflattenFromString(component)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
