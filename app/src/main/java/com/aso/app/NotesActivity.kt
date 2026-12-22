package com.aso.app

import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.media.MediaPlayer
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotesActivity : AppCompatActivity() {

    private lateinit var list: LinearLayout
    private var player: MediaPlayer? = null
    private var playing: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        Store.applyNight(Store.dark(this))
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !Store.dark(this@NotesActivity)
            isAppearanceLightNavigationBars = !Store.dark(this@NotesActivity)
        }
        val sv = ScrollView(this).apply { setBackgroundColor(Th.bg(context)) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        col.addView(TextView(this).apply {
            text = "←  Notas y capturas"
            textSize = 22f
            setTextColor(Th.ink(context))
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(4), dp(12), dp(4), dp(4))
            setOnClickListener { finish() }
        })
        col.addView(TextView(this).apply {
            text = "En la pantalla principal: 1 toque en el micrófono graba una nota de voz (otro toque la detiene); 2 toques toman una captura."
            textSize = 12f
            setTextColor(Th.mute(context))
            setPadding(dp(4), 0, dp(4), dp(12))
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(list)
        sv.addView(col)
        ViewCompat.setOnApplyWindowInsetsListener(sv) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(sv)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onStop() {
        super.onStop()
        stopPlayer()
    }

    private fun stopPlayer() {
        player?.release()
        player = null
        playing = null
    }

    private fun render() {
        list.removeAllViews()
        val files = File(filesDir, "notes").listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
        if (files.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Aún no hay nada."
                setTextColor(Th.mute(context))
                setPadding(dp(4), dp(8), 0, 0)
            })
            return
        }
        val fmt = SimpleDateFormat("d MMM · HH:mm", Locale.getDefault())
        files.forEach { f ->
            val isVoice = f.name.endsWith(".m4a")
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = box(Th.card(context), Th.line(context))
                setPadding(dp(12), dp(10), dp(8), dp(10))
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) }
            }
            if (isVoice) {
                row.addView(TextView(this).apply { text = "🎙"; textSize = 26f; setPadding(0, 0, dp(12), 0) })
            } else {
                val o = BitmapFactory.Options().apply { inSampleSize = 4 }
                row.addView(ImageView(this).apply {
                    setImageBitmap(BitmapFactory.decodeFile(f.absolutePath, o))
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }, LinearLayout.LayoutParams(dp(48), dp(80)).apply { rightMargin = dp(12) })
            }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(TextView(this).apply {
                text = if (isVoice) "Nota de voz" else "Captura"
                textSize = 15f
                setTextColor(Th.ink(context))
                setTypeface(typeface, Typeface.BOLD)
            })
            info.addView(TextView(this).apply {
                text = fmt.format(Date(f.lastModified()))
                textSize = 12f
                setTextColor(Th.mute(context))
            })
            row.addView(info, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(TextView(this).apply {
                text = if (isVoice) (if (playing == f.name) "⏹" else "▶") else "👁"
                textSize = 20f
                setTextColor(Th.ink(context))
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setOnClickListener { if (isVoice) togglePlay(f) else showImage(f) }
            })
            row.addView(TextView(this).apply {
                text = "✕"
                textSize = 18f
                setTextColor(Th.ink(context))
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setOnClickListener {
                    if (playing == f.name) stopPlayer()
                    f.delete()
                    render()
                }
            })
            list.addView(row)
        }
    }

    private fun togglePlay(f: File) {
        if (playing == f.name) {
            stopPlayer()
            render()
            return
        }
        stopPlayer()
        try {
            val p = MediaPlayer()
            p.setDataSource(f.absolutePath)
            p.prepare()
            p.setOnCompletionListener { stopPlayer(); render() }
            p.start()
            player = p
            playing = f.name
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo reproducir", Toast.LENGTH_SHORT).show()
        }
        render()
    }

    private fun showImage(f: File) {
        val iv = ImageView(this).apply {
            setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
            adjustViewBounds = true
        }
        AlertDialog.Builder(this).setView(iv).setPositiveButton("Cerrar", null).show()
    }
}
