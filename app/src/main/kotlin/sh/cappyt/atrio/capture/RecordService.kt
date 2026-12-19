package sh.cappyt.atrio.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import android.os.StatFs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.cappyt.atrio.R

/**
 * The foreground service of a recording, of type `mediaProjection`. It shows the notification first, then takes
 * the projection. It runs the stop when [RecordMachine] reaches `Stopping`, and gives the end of the recording back.
 */
class RecordService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val recorder get() = Recorder.get(this)
    @Volatile
    private var session: RecordSession? = null
    private var ticker: Job? = null
    @Volatile
    private var opening = false

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = recorder.stop(StopReason.ScreenOff)
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), RECEIVER_NOT_EXPORTED)
        scope.launch {
            recorder.state.collect { if (it == RecordState.Stopping) finish() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> begin(intent)
            ACTION_STOP -> recorder.stop()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun begin(intent: Intent) {
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        if (opening) return
        val data = intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        if (data == null || !recorder.machine.projectionReady()) {
            leave()
            return
        }
        opening = true
        val code = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        scope.launch {
            val machine = recorder.machine
            val startPaused = machine.pauseWanted
            try {
                val projection = getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data)
                    ?: error("the system gave no projection")
                val opened = RecordSession.open(
                    this@RecordService,
                    projection,
                    startPaused = startPaused,
                    ended = { recorder.stop(StopReason.ProjectionEnded) },
                    failed = { machine.projectionFailed() },
                )
                session = opened
                machine.onPause = { opened.setPaused(it) }
                if (machine.recordingStarted(opened.withSound)) {
                    if (machine.pauseWanted != startPaused) opened.setPaused(machine.pauseWanted)
                    ticker = scope.launch { tick(opened) }
                } else {
                    machine.onPause = null
                    session = null
                    withContext(Dispatchers.IO) { opened.stop(discard = true) }
                    leave()
                }
            } catch (_: Throwable) {
                machine.projectionFailed()
                leave()
            } finally {
                opening = false
            }
        }
    }

    private suspend fun tick(opened: RecordSession) {
        var sinceCheck = RecordSettings.SPACE_CHECK_MILLIS
        while (true) {
            delay(RecordSettings.TICK_MILLIS)
            recorder.machine.updateRecorded(opened.recordedMillis())
            sinceCheck += RecordSettings.TICK_MILLIS
            if (sinceCheck >= RecordSettings.SPACE_CHECK_MILLIS) {
                sinceCheck = 0
                if (RecordSettings.isLowSpace(freeBytes())) recorder.stop(StopReason.LowSpace)
            }
        }
    }

    private fun freeBytes(): Long = StatFs((getExternalFilesDir(null) ?: filesDir).path).availableBytes

    private suspend fun finish() {
        ticker?.cancel()
        recorder.machine.onPause = null
        val ending = session
        session = null
        val saved = withContext(Dispatchers.IO) { runCatching { ending?.stop() }.getOrNull() ?: false }
        recorder.machine.finished(saved)
        leave()
    }

    private fun leave() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.record_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val stop = PendingIntent.getService(
            this, 0, Intent(this, RecordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val icon = Icon.createWithResource(this, android.R.drawable.presence_video_online)
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(getString(R.string.record_notification))
            .setOngoing(true)
            .addAction(Notification.Action.Builder(icon, getString(R.string.record_stop), stop).build())
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterReceiver(screenOff)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ACTION_START = "sh.cappyt.atrio.capture.START"
        private const val ACTION_STOP = "sh.cappyt.atrio.capture.STOP"
        private const val EXTRA_RESULT_CODE = "resultCode"
        private const val EXTRA_DATA = "data"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1001

        internal fun startIntent(context: Context, resultCode: Int, data: Intent): Intent =
            Intent(context, RecordService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_DATA, data)
    }
}
