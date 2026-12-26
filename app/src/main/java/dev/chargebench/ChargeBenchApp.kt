package dev.chargebench

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.chargebench.core.Reading
import dev.chargebench.core.Session
import dev.chargebench.data.ActiveSession
import dev.chargebench.data.BatteryReader
import dev.chargebench.data.SessionStore
import dev.chargebench.data.deviceModel
import java.util.ArrayDeque
import java.util.concurrent.Executors

class ChargeBenchApp : Application() {
    val monitor by lazy { Monitor(this) }
}

/** The UI observes immutable snapshots. A single background looper owns sampling and all writes. */
class Monitor(private val app: Application) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Handler(HandlerThread("Battery sampling").apply { start() }.looper)
    private val exports = Executors.newSingleThreadExecutor()
    private val reader = BatteryReader(app)
    private val store = SessionStore(app)
    private val points = ArrayDeque<Reading>()
    private var visible = false
    private var active: ActiveSession? = null
    private var onEnded: (() -> Unit)? = null
    private var nextTick = 0L

    var live by mutableStateOf<List<Reading>>(emptyList())
        private set
    var recording by mutableStateOf<Session?>(null)
        private set
    var saved by mutableStateOf<List<Session>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    var changing by mutableStateOf(false)
        private set
    var exporting by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    init { worker.post { refresh(recover = true) } }

    private val tick = object : Runnable {
        override fun run() {
            if (!visible && active == null) return
            workSafely { capture() }
            nextTick += 1000L
            val now = SystemClock.uptimeMillis()
            if (nextTick <= now) nextTick = now + 1000L
            if (visible || active != null) worker.postAtTime(this, nextTick)
        }
    }

    fun setVisible(value: Boolean) {
        worker.post {
            visible = value
            if (active != null) {
                if (value) publish()
            } else {
                worker.removeCallbacks(tick)
                if (value) {
                    nextTick = SystemClock.uptimeMillis()
                    worker.post(tick)
                }
            }
        }
    }

    fun requestStart(context: Context) {
        if (changing || recording != null) return
        changing = true
        try {
            context.startForegroundService(Intent(context, RecordingService::class.java))
        } catch (e: RuntimeException) {
            startFailed(e)
        }
    }

    internal fun startFailed(e: Exception) {
        changing = false
        report("Couldn't start recording. Keep ChargeBench open and try again.", e)
    }

    internal fun begin(stopService: () -> Unit) {
        worker.post {
            if (active != null) return@post
            onEnded = stopService
            workSafely {
                val first = reader.read()
                active = store.start(deviceModel(), first)
                addToChart(first)
                publish()
                main.post { changing = false }
                worker.removeCallbacks(tick)
                nextTick = SystemClock.uptimeMillis() + 1000L
                worker.postAtTime(tick, nextTick)
            }
        }
    }

    internal fun transition(screenOn: Boolean?) {
        worker.post { if (active != null) workSafely { capture(screenOn) } }
    }

    fun finish(interrupted: Boolean = false) {
        if (!interrupted) changing = true
        worker.post {
            val session = active
            if (session == null) {
                main.post { changing = false }
                return@post
            }
            workSafely {
                session.add(reader.read().also { addToChart(it) })
                store.checkpoint(session, finish = !interrupted)
                active = null
                refresh(recover = interrupted)
                closeRecording(if (interrupted) "Recording interrupted. Samples saved." else "Session saved")
            }
        }
    }

    private fun capture(screenOn: Boolean? = null) {
        val reading = reader.read(screenOn)
        addToChart(reading)
        active?.let {
            it.add(reading)
            if (it.pending.size >= 10) store.checkpoint(it)
        }
        if (visible) publish()
    }

    private fun addToChart(sample: Reading) {
        points.addLast(sample)
        while (points.size > 360 || sample.elapsedMs - points.first.elapsedMs > 300_000) {
            points.removeFirst()
        }
    }

    private fun publish() {
        val snapshot = points.toList()
        val summary = active?.summary()
        main.post {
            live = snapshot
            recording = summary
        }
    }

    private inline fun workSafely(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            if (onEnded != null) {
                Log.e(TAG, "Recording error", e)
                active = null
                refresh(recover = true)
                closeRecording("Recording stopped. Check storage and saved sessions.")
            } else report("Unable to read battery data.", e)
        }
    }

    private fun closeRecording(text: String) {
        if (!visible) worker.removeCallbacks(tick)
        val stop = onEnded
        onEnded = null
        publish()
        main.post {
            stop?.invoke()
            changing = false
            message = text
        }
    }

    private fun refresh(recover: Boolean = false) {
        try {
            if (recover) store.recover()
            val rows = store.saved()
            main.post { saved = rows; loaded = true }
        } catch (e: Exception) {
            main.post { loaded = true }
            report("Couldn't read saved sessions. Check available storage.", e)
        }
    }

    fun delete(id: Long) {
        worker.post {
            try {
                store.delete(id)
                refresh()
                main.post { message = "Session deleted" }
            } catch (e: Exception) {
                report("Couldn't delete the session.", e)
            }
        }
    }

    fun export(id: Long, uri: Uri) {
        exporting = true
        exports.execute {
            try {
                val session = store.saved().first { it.id == id }
                val output = checkNotNull(app.contentResolver.openOutputStream(uri, "wt"))
                output.bufferedWriter(Charsets.UTF_8).use { store.export(session, it) }
                main.post { message = "CSV exported" }
            } catch (e: Exception) {
                report("Couldn't write the CSV. Try another destination.", e)
            } finally {
                main.post { exporting = false }
            }
        }
    }

    private fun report(text: String, e: Exception) {
        Log.e(TAG, text, e)
        main.post { message = text }
    }

    fun dismissMessage() { message = null }

    private companion object { const val TAG = "ChargeBench" }
}
