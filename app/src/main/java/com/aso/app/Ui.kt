package com.aso.app

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

/** Colores del tema (claro por defecto, estilo Windows 11). */
object Th {
    private fun c(v: Long): Int = v.toInt()
    fun bg(x: Context) = if (Store.dark(x)) c(0xFF202020) else c(0xFFF3F3F3)
    fun card(x: Context) = if (Store.dark(x)) c(0xFF2B2B2B) else c(0xFFFFFFFF)
    fun ink(x: Context) = if (Store.dark(x)) c(0xFFFFFFFF) else c(0xFF1B1B1B)
    fun mute(x: Context) = if (Store.dark(x)) c(0xFFA6A6A6) else c(0xFF5F5F5F)
    fun line(x: Context) = if (Store.dark(x)) c(0xFF404040) else c(0xFFE0E0E0)
    fun bar(x: Context) = if (Store.dark(x)) c(0xFF161616) else c(0xFFE6E6E6)
    fun acc(x: Context) = Store.accent(x)
}

fun Context.box(fill: Int, stroke: Int = 0, radius: Int = 4): GradientDrawable =
    GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        if (stroke != 0) setStroke(dp(1), stroke)
    }

fun Context.pill(label: String, main: Boolean = false, onClick: () -> Unit): TextView =
    TextView(this).apply {
        text = label
        textSize = 14f
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(10), dp(16), dp(10))
        if (main) {
            setTextColor(onColor(Th.acc(context)))
            background = box(Th.acc(context))
        } else {
            setTextColor(Th.ink(context))
            background = box(Th.card(context), Th.line(context))
        }
        setOnClickListener { onClick() }
    }

/** Icono de una app: imagen propia > logo dibujado > emoji. */
fun Context.iconView(item: AppItem, size: Int): View {
    val lp = LinearLayout.LayoutParams(dp(size), dp(size))
    val f = File(File(filesDir, "icons"), item.id + ".png")
    if (item.img && f.exists()) {
        return ImageView(this).apply {
            setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = lp
        }
    }
    val r = logoRes(item.logo)
    if (r != 0) {
        return ImageView(this).apply {
            setImageResource(r)
            layoutParams = lp
        }
    }
    return TextView(this).apply {
        text = item.ico
        textSize = (size - 6).toFloat()
        gravity = Gravity.CENTER
        includeFontPadding = false
        layoutParams = lp
    }
}
