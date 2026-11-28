package com.example.tvremote

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Floating wheel: arrows + OK. Drag the top bar to move, drag the bottom-right grip to resize, X to close. */
class OverlayView(
    context: Context,
    private val tv: TvClient,
    private val lp: WindowManager.LayoutParams,
    private val wm: WindowManager,
    private val onClose: () -> Unit
) : View(context) {

    private enum class Region { NONE, DRAG, CLOSE, RESIZE, KEY }

    private val d = resources.displayMetrics.density
    private val header = 34 * d
    private val minS = (150 * d).toInt()
    private val maxS = (380 * d).toInt()
    private val prefs = context.getSharedPreferences("overlay", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    private var region = Region.NONE
    private var pressedKey: String? = null
    private var downX = 0f; private var downY = 0f
    private var startX = 0; private var startY = 0; private var startS = 0
    private var lastConnect = 0L

    private val repeater = object : Runnable {
        override fun run() { pressedKey?.let { send(it) }; handler.postDelayed(this, 130) }
    }
    private val poll = object : Runnable {
        override fun run() { invalidate(); handler.postDelayed(this, 1500) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); handler.post(poll) }
    override fun onDetachedFromWindow() { handler.removeCallbacksAndMessages(null); super.onDetachedFromWindow() }

    private fun send(key: String) {
        if (tv.connected) tv.sendKey(key)
        else if (tv.ip.isNotBlank() && System.currentTimeMillis() - lastConnect > 3000) {
            lastConnect = System.currentTimeMillis(); tv.connect()
        }
    }

    private fun keyAt(x: Float, y: Float): String? {
        val s = min(width.toFloat(), height - header)
        val cx = width / 2f; val cy = header + (height - header) / 2f
        val dx = x - cx; val dy = y - cy
        val r = hypot(dx, dy)
        if (r > s / 2f) return null
        if (r < s * 0.2f) return "KEY_ENTER"
        return if (abs(dx) > abs(dy)) (if (dx > 0) "KEY_RIGHT" else "KEY_LEFT") else (if (dy > 0) "KEY_DOWN" else "KEY_UP")
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y; startS = lp.width
                region = when {
                    e.y < header -> if (e.x > width - header) Region.CLOSE else Region.DRAG
                    e.x > width - 34 * d && e.y > height - 34 * d -> Region.RESIZE
                    else -> {
                        val k = keyAt(e.x, e.y)
                        if (k != null) {
                            pressedKey = k
                            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            send(k)
                            if (k != "KEY_ENTER") handler.postDelayed(repeater, 400)
                            Region.KEY
                        } else Region.NONE
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (e.rawX - downX).toInt(); val dy = (e.rawY - downY).toInt()
                when (region) {
                    Region.DRAG -> { lp.x = startX + dx; lp.y = startY + dy; wm.updateViewLayout(this, lp) }
                    Region.RESIZE -> {
                        val s = (startS + max(dx, dy)).coerceIn(minS, maxS)
                        lp.width = s; lp.height = s + header.toInt(); wm.updateViewLayout(this, lp)
                    }
                    else -> {}
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(repeater); pressedKey = null
                if (region == Region.CLOSE && e.actionMasked == MotionEvent.ACTION_UP && e.y < header && e.x > width - header) onClose()
                if (region == Region.DRAG || region == Region.RESIZE)
                    prefs.edit().putInt("x", lp.x).putInt("y", lp.y).putInt("s", lp.width).apply()
                region = Region.NONE; invalidate()
            }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        // top bar
        fill.color = 0xE61B1F24.toInt(); c.drawRoundRect(0f, 0f, w, header, 14 * d, 14 * d, fill)
        fill.color = 0xFF5A6572.toInt()
        c.drawRoundRect(w / 2 - 22 * d, header / 2 - 2 * d, w / 2 + 22 * d, header / 2 + 2 * d, 2 * d, 2 * d, fill)
        stroke.color = 0xFFB8C2CC.toInt(); stroke.strokeWidth = 2 * d
        val xc = w - header / 2; val yc = header / 2; val o = 5 * d
        c.drawLine(xc - o, yc - o, xc + o, yc + o, stroke); c.drawLine(xc - o, yc + o, xc + o, yc - o, stroke)

        // wheel
        val s = min(w, h - header); val cx = w / 2; val cy = header + (h - header) / 2; val r = s / 2
        fill.color = 0xF22A3037.toInt(); c.drawCircle(cx, cy, r, fill)
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        fill.color = 0xFF414C58.toInt()
        when (pressedKey) {
            "KEY_UP" -> c.drawArc(box, -135f, 90f, true, fill)
            "KEY_RIGHT" -> c.drawArc(box, -45f, 90f, true, fill)
            "KEY_DOWN" -> c.drawArc(box, 45f, 90f, true, fill)
            "KEY_LEFT" -> c.drawArc(box, 135f, 90f, true, fill)
        }
        // chevrons
        stroke.color = 0xFFFFFFFF.toInt(); stroke.strokeWidth = s * 0.028f
        val a = r * 0.64f; val k = s * 0.075f
        for (angle in listOf(0f, 90f, 180f, 270f)) {
            c.save(); c.rotate(angle, cx, cy)
            val p = Path().apply {
                moveTo(cx - k, cy - a + k * 0.5f); lineTo(cx, cy - a - k * 0.5f); lineTo(cx + k, cy - a + k * 0.5f)
            }
            c.drawPath(p, stroke); c.restore()
        }
        // OK
        fill.color = when {
            pressedKey == "KEY_ENTER" -> 0xFFA6E8D9.toInt()
            tv.connected -> 0xFF7FD6C2.toInt()
            else -> 0xFF5A6572.toInt()
        }
        c.drawCircle(cx, cy, s * 0.2f, fill)
        text.color = 0xFF0D2A24.toInt(); text.textSize = s * 0.1f
        c.drawText("OK", cx, cy + text.textSize * 0.35f, text)
        // resize grip
        stroke.color = 0xFF8B97A3.toInt(); stroke.strokeWidth = 1.6f * d
        for (i in 1..3) c.drawLine(w - 4 * d - i * 5 * d, h - 4 * d, w - 4 * d, h - 4 * d - i * 5 * d, stroke)
    }
}
