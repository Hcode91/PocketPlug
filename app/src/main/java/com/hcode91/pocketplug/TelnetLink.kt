package com.hcode91.pocketplug

import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.zip.Inflater
import kotlin.concurrent.thread

/**
 * One telnet connection (RFC 854), with the options online text games use: window size,
 * terminal type, character set, prompts, hidden passwords and MCCP2 compression.
 * [onText], [onEcho] and [onClosed] arrive on the connection's own threads.
 */
class TelnetLink(
    val host: String,
    val port: Int,
    /** the game draws with the PC's own character set (code page 437) */
    private val pcCharset: Boolean,
    private val onText: (String) -> Unit,
    /** true while the server does the echoing: that is how a game hides a password */
    private val onEcho: (Boolean) -> Unit,
    private val onOpen: () -> Unit,
    /** null when the other side simply ended it */
    private val onClosed: (String?) -> Unit,
) {
    private var socket: Socket? = null
    @Volatile private var closed = false
    @Volatile var open = false; private set
    private val sendLock = Any()
    private var cols = 80
    private var rows = 24
    private var naws = false

    // what has been agreed, so that no option is answered twice (RFC 1143's loop)
    private val theirs = HashSet<Int>()
    private val ours = HashSet<Int>()
    private var typeAsked = 0
    @Volatile var utf8 = false; private set

    private var state = DATA
    private var verb = 0
    private val sub = ByteArrayOutputStream()
    private val out = StringBuilder()
    private val seq = ByteArray(4)
    private var seqLen = 0
    private var seqNeed = 0
    private var inflater: Inflater? = null

    fun start() {
        thread(name = "telnet") {
            var why: String? = null
            try {
                val s = Socket()
                socket = s
                if (closed) return@thread
                s.connect(InetSocketAddress(host, port), 15000)
                s.keepAlive = true; s.tcpNoDelay = true
                open = true
                onOpen()
                keepAlive()
                val b = ByteArray(8192)
                val ins = s.getInputStream()
                while (true) {
                    val n = ins.read(b)
                    if (n < 0) break
                    take(b, 0, n)
                    if (out.isNotEmpty()) { onText(out.toString()); out.setLength(0) }
                }
            } catch (e: java.net.UnknownHostException) { why = "Can't find $host. Is the phone online?"
            } catch (e: java.net.SocketTimeoutException) { why = "$host doesn't answer."
            } catch (e: java.net.ConnectException) { why = "$host isn't accepting connections right now."
            } catch (e: Exception) { why = e.message ?: "The connection was lost."
            } finally {
                open = false
                inflater?.end(); inflater = null; queue.shutdown()
                runCatching { socket?.close() }
                if (!closed) { closed = true; onClosed(why) }
            }
        }
    }

    fun close() {
        closed = true
        open = false
        thread { runCatching { socket?.close() } }
    }

    /** One typed line. */
    fun send(line: String) {
        val b = ByteArrayOutputStream()
        for (x in encode(line)) { b.write(x.toInt()); if (x.toInt() and 255 == IAC) b.write(IAC) }
        b.write(13); b.write(10)
        raw(b.toByteArray())
    }

    fun resize(c: Int, r: Int) {
        val w = c.coerceIn(20, 500); val h = r.coerceIn(5, 300)
        if (w == cols && h == rows) return
        cols = w; rows = h
        if (naws) sendSize()
    }

    // an idle connection is dropped by many mobile networks; "no operation" keeps it up without the game noticing
    private fun keepAlive() = thread(name = "telnet-idle", isDaemon = true) {
        while (!closed && open) { try { Thread.sleep(50_000) } catch (e: InterruptedException) { break }; if (open) raw(byteArrayOf(IAC.toByte(), NOP.toByte())) }
    }

    /** Sockets can't be used on the screen's own thread, so everything goes out through one queue. */
    private val queue = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "telnet-out").apply { isDaemon = true } }
    private fun raw(b: ByteArray) {
        if (closed) return
        runCatching { queue.execute { synchronized(sendLock) { runCatching { socket?.getOutputStream()?.run { write(b); flush() } } } } }
    }
    private fun say(vararg v: Int) = raw(ByteArray(v.size) { v[it].toByte() })

    private fun sendSize() {
        val b = ByteArrayOutputStream()
        b.write(IAC); b.write(SB); b.write(NAWS)
        for (v in intArrayOf(cols shr 8, cols and 255, rows shr 8, rows and 255)) { b.write(v); if (v == IAC) b.write(IAC) }
        b.write(IAC); b.write(SE)
        raw(b.toByteArray())
    }

    /** Bytes as they come from the network; compressed ones go through the inflater first. */
    private fun take(b: ByteArray, off: Int, len: Int) {
        val z = inflater
        if (z != null) { unpack(z, b, off, len); return }
        var i = off
        while (i < off + len) {
            byte(b[i++].toInt() and 255)
            inflater?.let { unpack(it, b, i, off + len - i); return }
        }
    }

    private fun unpack(z: Inflater, b: ByteArray, off: Int, len: Int) {
        z.setInput(b, off, len)
        val o = ByteArray(8192)
        while (true) {
            val n = z.inflate(o)
            for (k in 0 until n) byte(o[k].toInt() and 255)
            if (z.finished()) { // the game switched compression off again: the rest is plain
                val left = z.remaining
                inflater = null; z.end(); theirs -= MCCP2
                if (left > 0) take(b, off + len - left, left)
                return
            }
            if (n == 0) return
        }
    }

    private fun byte(c: Int) {
        when (state) {
            DATA -> if (c == IAC) state = CMD else char(c)
            CMD -> when (c) {
                IAC -> { char(IAC); state = DATA }
                WILL, WONT, DO, DONT -> { verb = c; state = OPTION }
                SB -> { sub.reset(); state = SUB }
                else -> state = DATA // go-ahead, end of record, no operation...
            }
            OPTION -> { state = DATA; option(verb, c) }
            SUB -> if (c == IAC) state = SUB_IAC else if (sub.size() < 4096) sub.write(c)
            SUB_IAC -> when (c) {
                SE -> { state = DATA; suboption(sub.toByteArray()) }
                IAC -> { sub.write(IAC); state = SUB }
                else -> state = DATA
            }
        }
    }

    private fun option(v: Int, o: Int) {
        when (v) {
            WILL -> if (o !in theirs) {
                if (o == ECHO || o == SGA || o == EOR || o == MCCP2 || o == CHARSET) { theirs += o; say(IAC, DO, o); if (o == ECHO) onEcho(true) }
                else say(IAC, DONT, o)
            }
            WONT -> if (theirs.remove(o)) { say(IAC, DONT, o); if (o == ECHO) onEcho(false) }
            DO -> if (o !in ours) {
                if (o == NAWS || o == TTYPE || o == SGA || o == CHARSET) { ours += o; say(IAC, WILL, o); if (o == NAWS) { naws = true; sendSize() } }
                else if (o == TIMING) say(IAC, WILL, o)
                else say(IAC, WONT, o)
            }
            DONT -> if (ours.remove(o)) { say(IAC, WONT, o); if (o == NAWS) naws = false }
        }
    }

    private fun suboption(s: ByteArray) {
        if (s.isEmpty()) return
        when (s[0].toInt() and 255) {
            // who we are, the kind of terminal, then what it can do: colours (ANSI, 256, 24-bit) and UTF-8
            TTYPE -> if (s.size > 1 && s[1].toInt() == 1) {
                val names = arrayOf("POCKETPLUG", "XTERM-256COLOR", "MTTS 269")
                val n = names[minOf(typeAsked++, 2)]
                raw(byteArrayOf(IAC.toByte(), SB.toByte(), TTYPE.toByte(), 0) + n.toByteArray() + byteArrayOf(IAC.toByte(), SE.toByte()))
            }
            CHARSET -> if (s.size > 2 && s[1].toInt() == 1) {
                val sep = s[2].toInt().toChar()
                val u = String(s, 3, s.size - 3, Charsets.ISO_8859_1).split(sep).firstOrNull { it.equals("UTF-8", true) || it.equals("UTF8", true) }
                if (u != null && !pcCharset) { utf8 = true; raw(byteArrayOf(IAC.toByte(), SB.toByte(), CHARSET.toByte(), 2) + u.toByteArray() + byteArrayOf(IAC.toByte(), SE.toByte())) }
                else say(IAC, SB, CHARSET, 3, IAC, SE)
            }
            MCCP2 -> if (inflater == null && MCCP2 in theirs) inflater = Inflater()
        }
    }

    /** Text: UTF-8 where it is valid UTF-8, else Western European; code page 437 for the games that draw with it. */
    private fun char(c: Int) {
        if (pcCharset) { out.append(if (c >= 0x80) CP437[c - 0x80] else c.toChar()); return }
        if (seqNeed > 0) {
            if (c and 0xC0 == 0x80) {
                seq[seqLen++] = c.toByte()
                if (seqLen == seqNeed) {
                    val t = String(seq, 0, seqLen, Charsets.UTF_8); seqNeed = 0
                    if ('\uFFFD' in t) for (k in 0 until seqLen) out.append(CP1252.decode(java.nio.ByteBuffer.wrap(seq, k, 1))) else { out.append(t); utf8 = true }
                }
                return
            }
            for (k in 0 until seqLen) out.append(CP1252.decode(java.nio.ByteBuffer.wrap(seq, k, 1)))
            seqNeed = 0
        }
        seqNeed = when { c in 0xC2..0xDF -> 2; c in 0xE0..0xEF -> 3; c in 0xF0..0xF4 -> 4; else -> 0 }
        if (seqNeed > 0) { seq[0] = c.toByte(); seqLen = 1; return }
        if (c < 0x80) out.append(c.toChar()) else out.append(CP1252.decode(java.nio.ByteBuffer.wrap(byteArrayOf(c.toByte()))))
    }

    private fun encode(s: String): ByteArray = when {
        pcCharset -> ByteArray(s.length) { val i = CP437.indexOf(s[it]); (if (s[it] < '\u0080') s[it].code else if (i >= 0) i + 0x80 else '?'.code).toByte() }
        utf8 -> s.toByteArray(Charsets.UTF_8)
        else -> s.toByteArray(CP1252)
    }

    companion object {
        private const val DATA = 0; private const val CMD = 1; private const val OPTION = 2; private const val SUB = 3; private const val SUB_IAC = 4
        private const val SE = 240; private const val NOP = 241; private const val SB = 250
        private const val WILL = 251; private const val WONT = 252; private const val DO = 253; private const val DONT = 254; private const val IAC = 255
        private const val ECHO = 1; private const val SGA = 3; private const val TIMING = 6; private const val TTYPE = 24; private const val EOR = 25
        private const val NAWS = 31; private const val CHARSET = 42; private const val MCCP2 = 86
        private val CP1252 = java.nio.charset.Charset.forName("windows-1252")
        /** code page 437, 0x80 to 0xFF */
        const val CP437 = "ÇüéâäàåçêëèïîìÄÅÉæÆôöòûùÿÖÜ¢£¥₧ƒáíóúñÑªº¿⌐¬½¼¡«»░▒▓│┤╡╢╖╕╣║╗╝╜╛┐└┴┬├─┼╞╟╚╔╩╦╠═╬╧╨╤╥╙╘╒╓╫╪┘┌█▄▌▐▀αßΓπΣσµτΦΘΩδ∞φε∩≡±≥≤⌠⌡÷≈°∙·√ⁿ²■\u00A0"
    }
}
