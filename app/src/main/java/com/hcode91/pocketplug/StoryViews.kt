package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.*
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How a story's page looks: colours, letters, and where its pictures come from. Sizes are in pixels. */
class StoryLook(val ctx: Context) {
    enum class Tint(val label: String, val back: Int, val ink: Int, val bar: Int, val barInk: Int, val typed: Int, val link: Int) {
        PAPER("paper", 0xFFF6F1E4.toInt(), 0xFF2A2722.toInt(), 0xFF3B3A52.toInt(), 0xFFF3EFE6.toInt(), 0xFF2A5B8C.toInt(), 0xFF9A3B1E.toInt()),
        NIGHT("night", 0xFF101218.toInt(), 0xFFD9DBE2.toInt(), 0xFF2A3042.toInt(), 0xFFF0F1F6.toInt(), 0xFFE8C15A.toInt(), 0xFF7FB2FF.toInt()),
        GREEN("green screen", 0xFF061008.toInt(), 0xFF4DF07A.toInt(), 0xFF12401F.toInt(), 0xFFB8FFCB.toInt(), 0xFFB8FFCB.toInt(), 0xFFB8FFCB.toInt()),
        AMBER("amber screen", 0xFF120B03.toInt(), 0xFFFFB02E.toInt(), 0xFF47300A.toInt(), 0xFFFFE0A8.toInt(), 0xFFFFE0A8.toInt(), 0xFFFFE0A8.toInt()),
    }
    enum class Font(val label: String, val face: Typeface) { SERIF("book", Typeface.SERIF), SANS("plain", Typeface.SANS_SERIF), MONO("typewriter", Typeface.MONOSPACE) }

    val density = ctx.resources.displayMetrics.density
    var tint = Tint.PAPER
    var font = Font.SERIF
    /** letter height */
    var size = 17f * ctx.resources.displayMetrics.scaledDensity
        set(v) { val d = ctx.resources.displayMetrics.scaledDensity; field = v.coerceIn(9f * d, 40f * d) }
    val pad = (12 * density).roundToInt()
    var picture: (Int) -> ByteArray? = { null }

    private val kept = object : android.util.LruCache<Int, Bitmap>(48 shl 20) { override fun sizeOf(k: Int, v: Bitmap) = v.byteCount }
    fun bitmap(n: Int): Bitmap? = kept.get(n) ?: runCatching {
        val b = picture(n) ?: return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(b, 0, b.size, o)
        var s = 1; while (o.outWidth / s > 2400 || o.outHeight / s > 2400) s *= 2
        BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = s })
    }.getOrNull()?.also { kept.put(n, it) }

    val cells = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = Typeface.MONOSPACE }
    var cw = 1f; private set
    var ch = 1f; private set
    /** the grid's letters, small enough for [want] of them across */
    fun measure(width: Int, want: Int) {
        cells.textSize = size * 0.86f
        val w = cells.measureText("M") * want
        if (w > width) cells.textSize *= max(0.5f, width / w)
        cw = cells.measureText("M"); val m = cells.fontMetrics; ch = (m.descent - m.ascent) * 1.06f
    }
}

/** One of a story's windows. */
interface StoryPane { val win: Int; fun content(c: JSONObject); fun look() }

/** The story itself: text that scrolls, with styles, links and pictures. A tap on a word gives the word. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class StoryText(ctx: Context, override val win: Int, private val l: StoryLook) : ScrollView(ctx), StoryPane {
    var onWord: ((String) -> Unit)? = null
    var onLink: ((Int, Int) -> Unit)? = null
    var onHold: ((String) -> Unit)? = null
    var onSize: ((Boolean) -> Unit)? = null
    private val pages = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private var fresh: View? = null
    private var pinched = false

    init { isFillViewport = true; pages.setPadding(l.pad, l.pad / 2, l.pad, l.pad); addView(pages, LayoutParams(-1, -2)); look() }

    override fun look() {
        setBackgroundColor(l.tint.back)
        for (i in 0 until pages.childCount) (pages.getChildAt(i) as TextView).let { dress(it); colour(it.text as Spanned); it.invalidate() }
    }
    private fun dress(t: TextView) { t.typeface = l.font.face; t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, l.size); t.setTextColor(l.tint.ink); t.setLineSpacing(0f, if (l.font == StoryLook.Font.MONO) 1.05f else 1.18f) }
    /** colours that belong to the look, not to the text */
    private class Ink(val link: Boolean) : CharacterStyle() { var c = 0; override fun updateDrawState(p: android.text.TextPaint) { p.color = c; if (link) p.isUnderlineText = true } }
    class Link(val value: Int)
    private fun colour(s: Spanned) { for (i in s.getSpans(0, s.length, Ink::class.java)) i.c = if (i.link) l.tint.link else l.tint.typed }

    private fun page() = TextView(context).apply {
        dress(this); setText(SpannableStringBuilder(), TextView.BufferType.SPANNABLE); breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE
        pages.addView(this, LinearLayout.LayoutParams(-1, -2))
    }

    fun clear() { pages.removeAllViews(); scrollTo(0, 0) }
    /** our own words, after the story's */
    fun note(s: String) { val t = page(); t.setText(SpannableStringBuilder(s).apply { setSpan(StyleSpan(Typeface.ITALIC), 0, length, 0) }, TextView.BufferType.SPANNABLE); show(t) }
    fun all(): String = (0 until pages.childCount).joinToString("\n") { (pages.getChildAt(it) as TextView).text.toString() }

    override fun content(c: JSONObject) {
        if (c.optBoolean("clear")) clear()
        val a = c.optJSONArray("text") ?: return
        var from = 0
        val last = pages.getChildAt(pages.childCount - 1) as TextView?
        if (last != null && a.length() > 0 && a.getJSONObject(0).optBoolean("append")) {
            val s = SpannableStringBuilder(last.text); line(s, a.getJSONObject(0).optJSONArray("content")); last.setText(s, TextView.BufferType.SPANNABLE); from = 1
        }
        if (from < a.length()) {
            val s = SpannableStringBuilder()
            for (i in from until a.length()) { if (i > from) s.append('\n'); line(s, a.getJSONObject(i).optJSONArray("content")) }
            // a cleared page needn't begin with the empty lines meant to scroll the old one away
            if (last == null) { var n = 0; while (n < s.length && s[n] == '\n') n++; s.delete(0, n) }
            val t = page(); t.setText(s, TextView.BufferType.SPANNABLE); show(t)
            while (pages.childCount > 150) pages.removeViewAt(0)
        }
    }

    private fun line(s: SpannableStringBuilder, a: JSONArray?) {
        for (i in 0 until (a?.length() ?: 0)) {
            val o = a!!.getJSONObject(i); val from = s.length
            val link = o.optInt("hyperlink")
            if (o.optString("special") == "image") {
                val b = l.bitmap(o.optInt("image"))
                if (b == null) s.append("[picture]") else {
                    val room = max(200, (if (width > 0) width else resources.displayMetrics.widthPixels) - l.pad * 2)
                    var w = o.optInt("width", b.width) * l.density; var h = o.optInt("height", b.height) * l.density
                    val small = h <= l.size * 2
                    if (w > room) { h *= room / w; w = room.toFloat() }
                    val tall = resources.displayMetrics.heightPixels * 0.6f; if (h > tall) { w *= tall / h; h = tall }
                    val d = android.graphics.drawable.BitmapDrawable(resources, b).apply { setBounds(0, 0, max(1, w.roundToInt()), max(1, h.roundToInt())) }
                    s.append('\uFFFC'); s.setSpan(ImageSpan(d, if (o.optString("alignment") == "inlineup" || !small) ImageSpan.ALIGN_BASELINE else ImageSpan.ALIGN_BOTTOM), from, s.length, 0)
                    // pictures at the margin stand on a line of their own: a phone has no room beside them
                    if (!small && o.optString("alignment").startsWith("margin") && i + 1 < a.length()) s.append('\n')
                }
            } else {
                s.append(o.optString("text")); if (s.length == from) continue
                fun span(x: Any) = s.setSpan(x, from, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                when (o.optString("style")) {
                    "emphasized", "note" -> span(StyleSpan(Typeface.ITALIC))
                    "preformatted" -> { span(TypefaceSpan("monospace")); span(RelativeSizeSpan(0.86f)) }
                    "header" -> { span(StyleSpan(Typeface.BOLD)); span(RelativeSizeSpan(1.4f)) }
                    "subheader" -> { span(StyleSpan(Typeface.BOLD)); span(RelativeSizeSpan(1.1f)) }
                    "alert" -> span(StyleSpan(Typeface.BOLD))
                    "blockquote" -> span(LeadingMarginSpan.Standard((24 * l.density).roundToInt()))
                    "input" -> { span(StyleSpan(Typeface.BOLD)); span(Ink(false).apply { c = l.tint.typed }) }
                }
            }
            if (link != 0 && s.length > from) { s.setSpan(Link(link), from, s.length, 0); s.setSpan(Ink(true).apply { c = l.tint.link }, from, s.length, 0) }
        }
    }

    /** New text: shown from its beginning if it is longer than the screen. */
    private fun show(t: View) { if (fresh == null) { fresh = t; post { settle() } } }
    private fun settle() {
        val t = fresh ?: return; fresh = null
        val end = max(0, pages.height - height)
        // (the line with the command just typed stays in sight above the answer)
        smoothScrollTo(0, min(end, max(0, t.top - (l.size * 1.6f).toInt())))
    }
    fun more() = pages.height - height - scrollY > l.size
    fun page(d: Int) = smoothScrollBy(0, d * (height - (l.size * 2).toInt()))
    fun toEnd() = post { smoothScrollTo(0, max(0, pages.height - height)) }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); if (h < oh && !more2(oh)) toEnd() }
    private fun more2(oh: Int) = pages.height - oh - scrollY > l.size

    private fun at(e: MotionEvent): Pair<Spanned, Int>? {
        val y = e.y + scrollY
        for (i in 0 until pages.childCount) { val t = pages.getChildAt(i) as TextView
            if (y < t.top || y >= t.bottom) continue
            val q = t.layout ?: return null; val x = e.x - t.left; val n = q.getLineForVertical((y - t.top).toInt())
            if (x < q.getLineLeft(n) - l.size / 2 || x > q.getLineRight(n) + l.size / 2) return null
            return (t.text as Spanned) to q.getOffsetForHorizontal(n, x).coerceIn(0, max(0, t.text.length - 1))
        }
        return null
    }

    private val tap = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val (s, o) = at(e) ?: run { onWord?.invoke(""); return true }
            s.getSpans(o, o + 1, Link::class.java).firstOrNull()?.let { onLink?.invoke(win, it.value); return true }
            onWord?.invoke(wordAt(s, o)); return true
        }
        override fun onLongPress(e: MotionEvent) {
            val (s, o) = at(e) ?: return
            val a = s.lastIndexOf('\n', max(0, o - 1)) + 1; val b = s.indexOf('\n', o).let { if (it < 0) s.length else it }
            if (b > a && !pinched) onHold?.invoke(s.substring(a, b).trim())
        }
    })
    private val pinch = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { l.size *= d.scaleFactor; pinched = true; look(); onSize?.invoke(false); return true }
        override fun onScaleEnd(d: ScaleGestureDetector) { onSize?.invoke(true) }
    })
    override fun onInterceptTouchEvent(e: MotionEvent): Boolean { seen(e); return e.pointerCount > 1 || super.onInterceptTouchEvent(e) }
    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.actionMasked != MotionEvent.ACTION_DOWN) seen(e); return if (pinched) true else super.onTouchEvent(e) }
    private fun seen(e: MotionEvent) { if (e.actionMasked == MotionEvent.ACTION_DOWN) pinched = false; pinch.onTouchEvent(e); if (!pinched) tap.onTouchEvent(e) }

    companion object {
        fun wordAt(s: CharSequence, o: Int): String {
            fun w(c: Char) = c.isLetterOrDigit() || c == '-' || c == '\'' || c == '’'
            if (o !in s.indices || !w(s[o])) return ""
            var a = o; var b = o; while (a > 0 && w(s[a - 1])) a--; while (b < s.length && w(s[b])) b++
            return s.substring(a, b).trim('-', '\'', '’').removeSuffix("'s").removeSuffix("’s")
        }
    }
}

/** A window of letters in rows and columns: the status line, menus, maps. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class StoryGrid(ctx: Context, override val win: Int, private val l: StoryLook) : View(ctx), StoryPane {
    var onCell: ((Int, Int, Int, Int) -> Unit)? = null
    var cursor: Point? = null
        set(v) { if (field != v) { field = v; invalidate() } }
    private class Span(val x: Int, val s: String, val style: String, val link: Int)
    private var rows = arrayOfNulls<List<Span>>(1)
    private val fill = Paint()
    fun rows(n: Int) { if (n != rows.size) { rows = rows.copyOf(max(1, n)); invalidate() } }
    override fun look() = invalidate()
    override fun content(c: JSONObject) {
        val a = c.optJSONArray("lines") ?: return
        for (i in 0 until a.length()) { val o = a.getJSONObject(i); val n = o.optInt("line"); if (n !in rows.indices) continue
            val out = ArrayList<Span>(); var x = 0; val t = o.optJSONArray("content")
            for (k in 0 until (t?.length() ?: 0)) { val q = t!!.getJSONObject(k); val s = q.optString("text"); out += Span(x, s, q.optString("style"), q.optInt("hyperlink")); x += s.length }
            rows[n] = out }
        contentDescription = rows.mapNotNull { r -> r?.joinToString("") { it.s }?.trim()?.ifEmpty { null } }.joinToString("\n")
        invalidate()
    }
    override fun onDraw(c: Canvas) {
        c.drawColor(l.tint.bar)
        val base = -l.cells.fontMetrics.ascent * 1.03f
        rows.forEachIndexed { n, r -> r?.forEach { s ->
            l.cells.isFakeBoldText = s.style in setOf("header", "subheader", "alert", "input"); l.cells.textSkewX = if (s.style == "emphasized") -0.2f else 0f
            l.cells.color = if (s.link != 0) Color.rgb(160, 205, 255) else l.tint.barInk; l.cells.isUnderlineText = s.link != 0
            // letter by letter where a font's other signs may be wider than its letters
            if (s.s.all { it in ' '..'~' }) c.drawText(s.s, s.x * l.cw, n * l.ch + base, l.cells)
            else s.s.forEachIndexed { i, q -> if (q != ' ') c.drawText(q.toString(), (s.x + i) * l.cw, n * l.ch + base, l.cells) }
        } }
        l.cells.isFakeBoldText = false; l.cells.textSkewX = 0f; l.cells.isUnderlineText = false
        cursor?.let { fill.color = l.tint.barInk; fill.alpha = 120; c.drawRect(it.x * l.cw, it.y * l.ch, (it.x + 1) * l.cw, (it.y + 1) * l.ch, fill) }
    }
    private val tap = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val x = (e.x / l.cw).toInt(); val y = (e.y / l.ch).toInt()
            onCell?.invoke(win, x, y, rows.getOrNull(y)?.firstOrNull { x >= it.x && x < it.x + it.s.length }?.link ?: 0); return true
        }
    })
    override fun onTouchEvent(e: MotionEvent) = tap.onTouchEvent(e)
}

/** A window a story draws in. Its points are as large as the phone's "dp". */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class StoryPicture(ctx: Context, override val win: Int, private val l: StoryLook) : View(ctx), StoryPane {
    var onPoint: ((Int, Int, Int) -> Unit)? = null
    private var bmp: Bitmap? = null
    private var back = Color.WHITE
    private val p = Paint(Paint.FILTER_BITMAP_FLAG)
    fun points(w: Int, h: Int) {
        val old = bmp; val pw = max(1, (w * l.density).roundToInt()); val ph = max(1, (h * l.density).roundToInt())
        if (old != null && old.width == pw && old.height == ph) return
        bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888).also { val c = Canvas(it); c.drawColor(back); old?.let { o -> c.drawBitmap(o, 0f, 0f, null) } }
        invalidate()
    }
    private fun rgb(s: String) = runCatching { Color.parseColor(s) }.getOrDefault(back)
    override fun look() {}
    override fun content(c: JSONObject) {
        val a = c.optJSONArray("draw") ?: return; val g = Canvas(bmp ?: return); val d = l.density
        for (i in 0 until a.length()) { val o = a.getJSONObject(i)
            when (o.optString("special")) {
                "setcolor" -> back = rgb(o.optString("color"))
                "fill" -> { val q = if (o.has("color")) rgb(o.optString("color")) else back
                    if (!o.has("width")) g.drawColor(q) else { p.color = q; val x = o.optInt("x"); val y = o.optInt("y"); g.drawRect(x * d, y * d, (x + o.optInt("width")) * d, (y + o.optInt("height")) * d, p) } }
                "image" -> l.bitmap(o.optInt("image"))?.let { b -> p.color = Color.BLACK; val x = o.optInt("x"); val y = o.optInt("y")
                    g.drawBitmap(b, null, RectF(x * d, y * d, (x + o.optInt("width", b.width)) * d, (y + o.optInt("height", b.height)) * d), p) }
            } }
        invalidate()
    }
    override fun onDraw(c: Canvas) { c.drawColor(back); bmp?.let { c.drawBitmap(it, 0f, 0f, null) } }
    private val tap = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onSingleTapUp(e: MotionEvent): Boolean { onPoint?.invoke(win, (e.x / l.density).toInt(), (e.y / l.density).toInt()); return true }
    })
    override fun onTouchEvent(e: MotionEvent) = tap.onTouchEvent(e)
}
