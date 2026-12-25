package com.openvista.prototype.ambient

import android.content.Context
import android.graphics.Canvas
import android.util.TypedValue
import android.widget.TextView

/**
 * Text drawn over live video with two shadows instead of one: a wide ambient shadow that lifts the
 * text off busy detail, then a tight contact shadow that gives thin glyphs a defined edge on bright
 * sky, sand or snow. Both follow the text's own alpha, so group fading and display-care motion keep
 * working, and nothing samples or freezes the video underneath.
 *
 * The shadows are set on the paint during drawing, not through [setShadowLayer], which would
 * invalidate the view and redraw it every frame.
 */
class OverlayText(context: Context) : TextView(context) {
    private val density = context.resources.displayMetrics.density

    init {
        // Registers the widest radius once, so TextView expands its clip and the halo is not cut off.
        setShadowLayer(MAX_AMBIENT_DP * density, 0f, density, AMBIENT)
    }

    override fun setTextSize(size: Float) {
        super.setTextSize(size)
        setShadowLayer(ambientRadius(), 0f, density, AMBIENT)
    }

    override fun setTextSize(unit: Int, size: Float) {
        super.setTextSize(unit, size)
        if (unit == TypedValue.COMPLEX_UNIT_SP || unit == TypedValue.COMPLEX_UNIT_DIP) setShadowLayer(ambientRadius(), 0f, density, AMBIENT)
    }

    override fun onDraw(canvas: Canvas) {
        val paint = paint
        paint.setShadowLayer(ambientRadius(), 0f, density * .75f, AMBIENT)
        super.onDraw(canvas)
        paint.setShadowLayer((textSize * .02f).coerceAtLeast(density * 1.1f), 0f, density * .5f, CONTACT)
        super.onDraw(canvas)
        paint.setShadowLayer(ambientRadius(), 0f, density, AMBIENT)
    }

    /** A 65 sp clock gets a broader halo than a 10 sp caption, within fixed bounds. */
    private fun ambientRadius() = (textSize * .15f).coerceIn(MIN_AMBIENT_DP * density, MAX_AMBIENT_DP * density)

    private companion object {
        const val MIN_AMBIENT_DP = 4f
        const val MAX_AMBIENT_DP = 12f
        const val AMBIENT = 0x6B000000
        const val CONTACT = 0x99000000.toInt()
    }
}
