package sh.cappyt.atrio.capture

import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

/** Asks the system for the screen capture, gives the result to [RecordService] and finishes. */
class CaptureActivity : ComponentActivity() {
    private var answered = false

    private val capture = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        answered = true
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            startForegroundService(RecordService.startIntent(this, result.resultCode, data))
        } else {
            Recorder.get(this).machine.captureRefused()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val manager = getSystemService(MediaProjectionManager::class.java)
            capture.launch(manager.createScreenCaptureIntent())
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!answered && isFinishing) Recorder.get(this).machine.captureRefused()
    }
}
