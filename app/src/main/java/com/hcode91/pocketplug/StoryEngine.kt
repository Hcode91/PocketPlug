package com.hcode91.pocketplug

import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlin.concurrent.thread

/**
 * An interpreter running on a thread of its own, talking JSON over two pipes (RemGlk's protocol, the one of
 * https://eblong.com/zarf/glk/glkote/docs.html). One per process: the interpreters keep their state in globals, so
 * [StoryActivity] has a process to itself and ends it when it closes.
 */
class StoryEngine(private val interpreter: String, private val args: List<String>, private val onTurn: (JSONObject) -> Unit, private val onEnd: () -> Unit) {
    private val ui = Handler(Looper.getMainLooper())
    private val pipes = makePipes()
    private val out get() = pipes.out

    fun start() {
        thread(name = "story") { Native.story(interpreter, args.toTypedArray(), pipes.itsIn, pipes.itsOut) }
        thread(name = "story-reader") {
            runCatching {
                pipes.back.bufferedReader().use { r ->
                    val s = StringBuilder()
                    while (true) {
                        val l = r.readLine() ?: break
                        // a turn ends with an empty line; an error is a turn of its own without one
                        if (l.isNotBlank()) s.append(l).append('\n')
                        if (s.isNotEmpty() && (l.isBlank() || s.startsWith("{\"type\":\"error\""))) { val t = s.toString(); s.setLength(0); take(t) }
                    }
                    if (s.isNotBlank()) take(s.toString())
                }
            }
            ui.post(onEnd)
        }
    }
    private fun take(t: String) { val o = runCatching { JSONObject(t) }.getOrElse { JSONObject().put("type", "error").put("message", t.take(300)) }; ui.post { onTurn(o) } }

    fun send(o: JSONObject) { runCatching { out.write((o.toString() + "\n").toByteArray()); out.flush() } }

    /** the interpreter's two ends, and ours */
    class Pipes(val itsIn: Int, val out: OutputStream, val itsOut: Int, val back: InputStream)

    companion object {
        /** (replaced in tests, which have no Android pipes) */
        var makePipes: () -> Pipes = {
            val a = ParcelFileDescriptor.createPipe(); val b = ParcelFileDescriptor.createPipe()
            Pipes(a[0].detachFd(), ParcelFileDescriptor.AutoCloseOutputStream(a[1]), b[1].detachFd(), ParcelFileDescriptor.AutoCloseInputStream(b[0]))
        }
        /** the interpreter for a machine, and the options it starts with */
        fun of(machine: String, dir: File, restore: Boolean): Pair<String, List<String>> {
            val common = listOf("story", "-filedir", dir.path, "-onlyfiledir", "yes")
            return when (machine) {
                "hugo" -> "hugo" to common + if (restore) listOf("--restore") else emptyList()
                else -> "glulxe" to common + listOf("--undo", "50", "--autosave", "--autoskiparrange", "--autodir", dir.path) + if (restore) listOf("--autorestore") else emptyList()
            }
        }
        val KEPT = listOf("autosave.json", "autosave.glksave", "autosave.undos")
    }
}
