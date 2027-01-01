package com.hcode91.pocketplug

object Native {
    init { System.loadLibrary("pocketplug") }

    @JvmStatic external fun create(machineId: String): Long
    /** Returns null on success, or an error message. */
    @JvmStatic external fun load(handle: Long, names: Array<String>, paths: Array<String>): String?
    @JvmStatic external fun destroy(handle: Long)
    @JvmStatic external fun reset(handle: Long)
    /** [width, height, refresh * 1000, sampleRate, sound channels] */
    @JvmStatic external fun videoInfo(handle: Long): IntArray
    @JvmStatic external fun setAnalog(handle: Long, stick: Int, x: Float, y: Float)
    /** Press console buttons once; the core holds them until the game reacts. */
    @JvmStatic external fun tapInputs(handle: Long, mask: Int): Boolean
    @JvmStatic external fun runFrame(handle: Long, inputs: Int, pixels: IntArray, audio: ShortArray): Int
    @JvmStatic external fun saveState(handle: Long, path: String): Boolean
    @JvmStatic external fun loadState(handle: Long, path: String): Boolean
    /** Real-time machines: fast-forward the clock silently. False if unsupported. */
    @JvmStatic external fun advanceTime(handle: Long, seconds: Double): Boolean
    @JvmStatic external fun setWallClock(handle: Long, localSeconds: Long)
    @JvmStatic external fun setOption(handle: Long, id: Int, value: Int)
    /** Computers: a key of the machine's own keyboard went down / up. */
    @JvmStatic external fun keyEvent(handle: Long, code: Int, down: Boolean)
    /** Load a disk image into a drive; null on success, else an error. */
    @JvmStatic external fun mediaInsert(handle: Long, drive: Int, path: String): String?
    /** A picture for a toy's camera sensor (ARGB, w x h, upright). */
    @JvmStatic external fun cameraFrame(handle: Long, px: IntArray, w: Int, h: Int)
    /** Sound from the phone's microphone (mono) for machines with one. */
    @JvmStatic external fun micInput(handle: Long, samples: ShortArray, n: Int, rate: Int)
    /** Write a drive's image back if it changed. */
    @JvmStatic external fun mediaSave(handle: Long, drive: Int, path: String): Boolean
    @JvmStatic external fun mediaEject(handle: Long, drive: Int)
    /** Bit n = drive n busy recently. */
    @JvmStatic external fun mediaActivity(handle: Long): Int
    /** Draw this translation file over the game's own text (null: the original); null on success, else the error. */
    @JvmStatic external fun translate(handle: Long, text: String?): String?
    /** Achievements: the rules text and the ids already unlocked; null on success, else the error. */
    @JvmStatic external fun achLoad(handle: Long, rules: String, unlocked: Array<String>): String?
    /** Indices (file order) of the achievements unlocked by the last frame, or null. */
    @JvmStatic external fun achCheck(handle: Long): IntArray?
    /** The sorter: the first sectors of the disc in a CHD, after a kind byte ('c' CD, 'd' DVD, 'g' GD-ROM); null if not a disc */
    @JvmStatic external fun chdDiscHead(path: String): ByteArray?

    /** BeOS: makes the PC's hard disk [hd] and start floppy [boot] from the user's disc image; null on success. Takes a while. */
    @JvmStatic external fun beosDisk(disc: String, hd: String, boot: String, mb: Int): String?
    /** FreeBSD 4's second disc [disc] made into the hard disk [hd]; null, or what went wrong */
    @JvmStatic external fun freebsdDisk(disc: String, hd: String): String?
    /** Runs an interpreter for interactive fiction until the story ends, talking JSON over two pipes (StoryEngine). Once per process. */
    @JvmStatic external fun story(interpreter: String, args: Array<String>, input: Int, output: Int): Int
    /** how far [beosDisk] is, in percent */
    @JvmStatic external fun beosProgress(): Int

    // ---- RetroAchievements (softcore); the app sends the HTTP requests ----
    @JvmStatic external fun raInit(userAgent: String)
    @JvmStatic external fun raUserAgent(): String
    /** password or token (the other null) */
    @JvmStatic external fun raLogin(user: String, password: String?, token: String?)
    @JvmStatic external fun raLogout()
    @JvmStatic external fun raLoadGame(handle: Long, console: Int, path: String)
    @JvmStatic external fun raUnloadGame(handle: Long)
    /** after a frame (ran) or while paused: applies answers, checks achievements */
    @JvmStatic external fun raFrame(ran: Boolean)
    /** the same without a machine: only applies the answers that came in */
    @JvmStatic external fun raIdle()
    @JvmStatic external fun raLoggedIn(): Boolean
    /** [id, url, post, content type] per request, or null */
    @JvmStatic external fun raRequests(): Array<String>?
    @JvmStatic external fun raHttpDone(id: Int, status: Int, body: String)
    /** fields separated by character 0x1f, see retroach.h */
    @JvmStatic external fun raEvents(): Array<String>?
}
