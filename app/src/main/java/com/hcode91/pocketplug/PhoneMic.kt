package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

/** The phone's microphone as a machine's: mono 16-bit pieces at [rate] on a thread of its own. */
class PhoneMic(private val rate: Int, private val onSound: (ShortArray, Int) -> Unit) {
    @Volatile private var running = false
    private var thread: Thread? = null

    @SuppressLint("MissingPermission")   // the caller has asked
    fun start(): Boolean {
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return false
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate / 10 * 2))
        }.getOrNull() ?: return false
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return false }
        running = true
        thread = Thread({
            runCatching {
                rec.startRecording()
                val buf = ShortArray(rate / 60)
                while (running) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n > 0) onSound(buf, n) else if (n < 0) break
                }
                rec.stop()
            }
            rec.release()
        }, "PocketPlug-mic").apply { start() }
        return true
    }

    fun stop() { running = false; thread?.join(500); thread = null }
}
