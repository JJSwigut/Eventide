package com.jjswigut.eventide.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import com.jjswigut.eventide.R
import com.jjswigut.eventide.ui.theme.PrimaryDark
import com.jjswigut.eventide.ui.theme.PrimaryLight
import kotlin.math.roundToInt

/** Static map artwork: no attached Compose views or invalidation collectors per marker. */
internal class MapPins(context: Context) {
    private val metrics = context.resources.displayMetrics
    private fun dp(value: Int) = (value * metrics.density).roundToInt()
    private fun sp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value.toFloat(), metrics)
    private val icon = requireNotNull(context.getDrawable(R.drawable.map_pin)).toBitmap(dp(43), dp(56))
    private val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textSize = sp(14)
        strokeJoin = Paint.Join.ROUND
        strokeWidth = dp(2).toFloat()
    }
    private val badge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }

    fun cluster(count: Int): Bitmap {
        val size = dp(50)
        val center = size / 2f
        val text = count.toString()
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        badge.color = PrimaryLight.toArgb()
        canvas.drawCircle(center, center, center, badge)
        badge.color = PrimaryDark.toArgb()
        canvas.drawCircle(center, center, center - dp(2), badge)
        badge.color = PrimaryLight.toArgb()
        badge.textSize = minOf(sp(20), dp(28).toFloat())
        badge.textSize *= minOf(1f, dp(38) / badge.measureText(text))
        canvas.drawText(text, center, center - (badge.ascent() + badge.descent()) / 2, badge)
        return bitmap
    }

    fun station(name: String): Bitmap {
        val width = dp(100)
        val layout = StaticLayout.Builder.obtain(name, 0, name.length, label, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
        val pad = dp(2)
        val bitmap = createBitmap(width + 2 * pad, icon.height + layout.height + 2 * pad)
        val canvas = Canvas(bitmap)
        canvas.drawBitmap(icon, (bitmap.width - icon.width) / 2f, 0f, null)
        canvas.translate(pad.toFloat(), (icon.height + pad).toFloat())
        label.style = Paint.Style.STROKE
        label.color = Color.WHITE
        layout.draw(canvas)
        label.style = Paint.Style.FILL
        label.color = Color.BLACK
        layout.draw(canvas)
        return bitmap
    }
}
