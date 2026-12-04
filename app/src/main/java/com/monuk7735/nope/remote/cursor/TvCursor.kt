package com.monuk7735.nope.remote.cursor

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * The TV cursor, like an air-mouse remote's: over network ADB, starts Android's built-in `hid`
 * tool on the TV with a virtual USB mouse ("Better Nope Cursor"). The TV then shows its own
 * system pointer, exactly as with a mouse dongle. No Bluetooth and nothing installed on the TV;
 * the TV just needs network debugging on (port 5555) and to allow this app's key once.
 *
 * All network work happens on one background thread per session.
 */
object TvCursor {
    private const val TAG = "TvCursor"

    sealed interface State {
        data object Idle : State
        data object Connecting : State

        /** The TV is showing "Allow debugging?" for this app's key. */
        data object WaitingForApproval : State
        data object Connected : State

        /** Network debugging is off on the TV (nothing listens on its ADB port). */
        data object DebuggingOff : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    @Volatile private var session: Session? = null

    val isConnected: Boolean get() = session?.connected == true

    /** Connects to the TV at [host] (no-op if already connected or connecting to it). */
    fun start(context: Context, host: String) {
        val current = session
        if (current != null && current.host == host && current.alive) return
        current?.stop()
        val keyFile = File(context.applicationContext.filesDir, "adb/adbkey")
        keyFile.parentFile?.mkdirs()
        val s = Session(host, keyFile)
        session = s
        s.start()
    }

    /** Disconnects; the TV removes the virtual mouse and its pointer fades. */
    fun stop() {
        session?.stop()
        session = null
        _state.value = State.Idle
    }

    /** Moves the pointer by (dx, dy) mouse counts. */
    fun move(dx: Int, dy: Int) {
        val s = session ?: return
        var x = dx
        var y = dy
        var guard = 0
        while ((x != 0 || y != 0) && guard++ < 16) {
            val sx = x.coerceIn(-127, 127)
            val sy = y.coerceIn(-127, 127)
            s.queue(Report(s.buttons, sx, sy, 0))
            x -= sx
            y -= sy
        }
    }

    /** Scrolls the wheel; positive scrolls up. */
    fun scroll(steps: Int) {
        val s = session ?: return
        if (steps != 0) s.queue(Report(s.buttons, 0, 0, steps.coerceIn(-127, 127)))
    }

    /** Presses or releases the left button (hold + move = drag). */
    fun setLeftButton(pressed: Boolean) {
        val s = session ?: return
        s.buttons = if (pressed) s.buttons or 1 else s.buttons and 1.inv()
        s.queue(Report(s.buttons, 0, 0, 0))
    }

    fun click() {
        setLeftButton(true)
        setLeftButton(false)
    }

    /** Wakes the TV's pointer up without really moving it. */
    fun nudge() {
        move(1, 0)
        move(-1, 0)
    }

    internal data class Report(val buttons: Int, val dx: Int, val dy: Int, val wheel: Int)

    private class Session(val host: String, val keyFile: File) {
        private val reports = LinkedBlockingQueue<Report>()
        private var thread: Thread? = null

        @Volatile private var connection: AdbConnection? = null

        @Volatile var alive = true
            private set

        @Volatile var connected = false
            private set

        @Volatile var buttons = 0

        fun queue(r: Report) {
            if (connected) reports.offer(r)
        }

        fun start() {
            thread = Thread({ run() }, "tv-cursor").apply {
                isDaemon = true
                start()
            }
        }

        fun stop() {
            alive = false
            connected = false
            connection?.close()
            thread?.interrupt()
        }

        private fun publish(s: State) {
            if (alive && session === this) _state.value = s
        }

        private fun run() {
            publish(State.Connecting)
            try {
                val key = AdbKey.loadOrCreate(keyFile)
                val conn = AdbConnection.connect(
                    host = host,
                    port = AdbConnection.DEFAULT_PORT,
                    key = key,
                    keyName = "Better Nope Remote@" + (Build.MODEL ?: "phone").replace(' ', '_'),
                    onWaitingForApproval = { publish(State.WaitingForApproval) },
                )
                connection = conn
                if (!alive) {
                    conn.close()
                    return
                }
                val stream = conn.open("exec:hid -")
                stream.write(HidMouseScript.register().toByteArray())
                connected = true
                publish(State.Connected)
                pump(stream)
                if (alive) publish(State.Failed("Lost the connection to the TV"))
            } catch (e: AdbUnreachableException) {
                Log.i(TAG, "ADB unreachable: ${e.message}")
                publish(if (e.message?.contains("TLS") == true) State.Failed(e.message!!) else State.DebuggingOff)
            } catch (e: AdbNotAllowedException) {
                publish(State.Failed("The TV didn't allow debugging for this phone. Tap Try again and choose Allow (tick Always allow)."))
            } catch (e: InterruptedException) {
                // Stopped.
            } catch (e: Exception) {
                Log.w(TAG, "Cursor session failed", e)
                if (alive) publish(State.Failed(e.message ?: "Couldn't start the cursor on the TV"))
            } finally {
                connected = false
                alive = false
                connection?.close()
            }
        }

        /** Sends queued reports, batching whatever piled up while the last write was in flight. */
        private fun pump(stream: AdbConnection.AdbStream) {
            val batch = ArrayList<Report>(64)
            while (alive && !stream.isClosed) {
                val first = reports.poll(1, TimeUnit.SECONDS) ?: continue
                batch.clear()
                batch += first
                reports.drainTo(batch, 255)
                try {
                    stream.write(HidMouseScript.reports(HidMouseScript.coalesce(batch)).toByteArray())
                } catch (e: IOException) {
                    return
                }
            }
        }
    }

    /** JSON lines for the `hid` shell tool. */
    internal object HidMouseScript {
        /** 3-button relative mouse with a wheel: [buttons, x, y, wheel]. */
        val DESCRIPTOR = intArrayOf(
            0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x09, 0x01, 0xA1, 0x00,
            0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01,
            0x95, 0x03, 0x75, 0x01, 0x81, 0x02, 0x95, 0x01, 0x75, 0x05, 0x81, 0x03,
            0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F,
            0x75, 0x08, 0x95, 0x03, 0x81, 0x06, 0xC0, 0xC0,
        )

        fun register(): String =
            "{\"id\":1,\"command\":\"register\",\"name\":\"Better Nope Cursor\",\"vid\":4617,\"pid\":1," +
                "\"bus\":\"usb\",\"descriptor\":[${DESCRIPTOR.joinToString(",")}]}\n"

        fun reports(list: List<Report>): String = buildString {
            for (r in list) {
                append("{\"id\":1,\"command\":\"report\",\"report\":[")
                append(r.buttons and 0xFF).append(',')
                append(r.dx and 0xFF).append(',')
                append(r.dy and 0xFF).append(',')
                append(r.wheel and 0xFF).append("]}\n")
            }
        }

        /** Merges consecutive plain moves with the same buttons (keeps clicks and scrolls in order). */
        fun coalesce(list: List<Report>): List<Report> {
            val out = ArrayList<Report>(list.size)
            for (r in list) {
                val last = out.lastOrNull()
                if (last != null && r.wheel == 0 && last.wheel == 0 && last.buttons == r.buttons &&
                    (r.dx != 0 || r.dy != 0) && (last.dx != 0 || last.dy != 0)
                ) {
                    val nx = last.dx + r.dx
                    val ny = last.dy + r.dy
                    if (nx in -127..127 && ny in -127..127) {
                        out[out.size - 1] = Report(r.buttons, nx, ny, 0)
                        continue
                    }
                }
                out += r
            }
            return out
        }
    }
}
