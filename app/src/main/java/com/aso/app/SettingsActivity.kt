package com.aso.app

import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import java.io.File

class SettingsActivity : AppCompatActivity() {

    private lateinit var content: LinearLayout
    private var items = mutableListOf<AppItem>()

    // estado del editor de iconos
    private var edBmp: Bitmap? = null
    private var edClear = false
    private var edPreview: ImageView? = null
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImagePicked(uri)
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
    private fun hexOf(c: Int) = String.format("#%06X", 0xFFFFFF and c)
    private fun parseHex(s: String): Int? =
        try { android.graphics.Color.parseColor(s.trim()) } catch (e: Exception) { null }

    override fun onCreate(savedInstanceState: Bundle?) {
        Store.applyNight(Store.dark(this))
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !Store.dark(this@SettingsActivity)
            isAppearanceLightNavigationBars = !Store.dark(this@SettingsActivity)
        }
        val sv = ScrollView(this).apply { setBackgroundColor(Th.bg(context)) }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        sv.addView(content)
        ViewCompat.setOnApplyWindowInsetsListener(sv) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(sv)
        items = Store.load(this)
        render()
        if (intent.getBooleanExtra("add", false)) {
            editor(newItem(Preset("", "https://", PALETTE[0], "🌐")), true)
        }
    }

    // ------------------------------------------------------------- ayudas de UI

    private fun label(t: String, sizeSp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t
        textSize = sizeSp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun section(t: String) = label(t, 13f, Th.mute(this), true).apply {
        setPadding(dp(4), dp(20), 0, dp(6))
    }

    private fun panel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = box(Th.card(context), Th.line(context))
        setPadding(dp(14), dp(10), dp(14), dp(10))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(8) }
    }

    private fun segmented(opts: List<Pair<String, String>>, cur: String, onPick: (String) -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = box(Th.bg(context), Th.line(context))
            opts.forEach { (k, name) ->
                val on = k == cur
                addView(TextView(context).apply {
                    text = name
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    setTextColor(if (on) onColor(Th.acc(context)) else Th.ink(context))
                    if (on) background = box(Th.acc(context))
                    setOnClickListener { onPick(k) }
                })
            }
        }

    private fun swatches() = LinearLayout(this).apply {
        val cur = Th.acc(context)
        ACCENTS.forEach { c ->
            val d = View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(c)
                    if (c == cur) setStroke(dp(3), Th.ink(context)) else setStroke(dp(1), Th.line(context))
                }
                setOnClickListener { Store.setAccent(this@SettingsActivity, c); render() }
            }
            addView(d, LinearLayout.LayoutParams(dp(30), dp(30)).apply { setMargins(0, 0, dp(10), 0) })
        }
    }

    private fun setting(title: String, control: View): View = panel().apply {
        addView(label(title, 14f, Th.ink(context)))
        addView(control, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(8) })
    }

    private fun toolRow(ico: String, title: String, sub: String, onClick: () -> Unit): View = panel().apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(TextView(context).apply { text = ico; textSize = 22f; setPadding(0, 0, dp(14), 0) })
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        col.addView(label(title, 15f, Th.ink(context), true))
        col.addView(label(sub, 12f, Th.mute(context)))
        addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        setOnClickListener { onClick() }
    }

    // ------------------------------------------------------------------ pantalla

    private fun render() {
        content.removeAllViews()

        content.addView(label("←  Ajustes", 22f, Th.ink(this), true).apply {
            setPadding(dp(4), dp(12), dp(4), dp(8))
            setOnClickListener { finish() }
        })

        // ---- Apariencia
        content.addView(section("APARIENCIA"))
        content.addView(setting("Tema", segmented(
            listOf("light" to "Claro", "dark" to "Oscuro"), if (Store.dark(this)) "dark" else "light"
        ) { v -> Store.setDark(this, v == "dark"); render() }))
        content.addView(setting("Vista de los sitios (escritorio usa enlaces www.)", segmented(
            listOf("desk" to "Escritorio", "mob" to "Móvil"), if (Store.desktopView(this)) "desk" else "mob"
        ) { v -> Store.setDesktopView(this, v == "desk"); render() }))
        content.addView(setting("Pestañas", segmented(
            listOf("icon" to "Iconos", "name" to "Nombres", "both" to "Ambos"), Store.tabsMode(this)
        ) { v -> Store.setTabsMode(this, v); render() }))
        content.addView(setting("Color del tema", swatches()))

        // ---- Seguridad
        content.addView(section("SEGURIDAD"))
        content.addView(panel().apply {
            addView(CheckBox(context).apply {
                text = "Pedir código al abrir la app"
                setTextColor(Th.ink(context))
                isChecked = Store.lockOn(context)
                setOnCheckedChangeListener { _, v -> Store.setLockOn(this@SettingsActivity, v) }
            })
        })
        content.addView(toolRow("🔐", "Cambiar código", "Son 4 números") { changeCodeDialog() })
        content.addView(toolRow("💛", "Mis frases", "Mensajes que verás al abrir la app") { phrasesDialog() })

        // ---- Mis aplicaciones
        content.addView(section("MIS APLICACIONES"))
        items.forEachIndexed { idx, item -> content.addView(appRow(idx, item)) }
        val btns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, 0)
        }
        btns.addView(pill("+ Agregar", true) { choosePreset() })
        btns.addView(pill("Restablecer") { confirmReset() },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = dp(8) })
        content.addView(btns)

        // ---- Herramientas
        content.addView(section("HERRAMIENTAS"))
        content.addView(toolRow("🎙", "Notas y capturas", "Tus notas de voz y capturas guardadas") {
            startActivity(Intent(this, NotesActivity::class.java))
        })
        content.addView(toolRow("📥", "Descargas", "Abrir las descargas del celular") {
            try { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) } catch (e: Exception) { toast("No se pudo abrir") }
        })
        content.addView(toolRow("🔗", "Abrir enlaces en ASO", "Que los enlaces de otras apps abran aquí") { linksDialog() })
        content.addView(toolRow("🔑", "Inicio de sesión", "Contraseñas y llaves guardadas") { loginDialog() })
        content.addView(toolRow("✨", "ASO Pro", "Espacios, temas y bienestar digital") { proDialog() })
        content.addView(toolRow("ℹ️", "Versión", "ASO 0.3.0") {})
    }

    private fun appRow(idx: Int, item: AppItem): View = panel().apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(iconView(item, 28))
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(6), 0)
        }
        col.addView(label(item.name, 15f, Th.ink(context), true))
        col.addView(label(item.url, 11f, Th.mute(context)).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        fun act(sym: String, f: () -> Unit) = TextView(context).apply {
            text = sym
            textSize = 19f
            setTextColor(Th.ink(context))
            setPadding(dp(9), dp(6), dp(9), dp(6))
            setOnClickListener { f() }
        }
        addView(act("↑") { if (idx > 0) { items.add(idx - 1, items.removeAt(idx)); persist() } })
        addView(act("↓") { if (idx < items.size - 1) { items.add(idx + 1, items.removeAt(idx)); persist() } })
        addView(act("✎") { editor(item, false) })
        addView(act("✕") {
            AlertDialog.Builder(this@SettingsActivity)
                .setMessage("¿Quitar ${item.name}?")
                .setPositiveButton("Quitar") { _, _ -> items.remove(item); persist() }
                .setNegativeButton("Cancelar", null).show()
        })
    }

    private fun persist() {
        Store.save(this, items)
        render()
    }

    // ------------------------------------------------------------------ diálogos

    private fun changeCodeDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), 0)
        }
        fun field(h: String) = EditText(this).apply {
            hint = h
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(4))
            setSingleLine()
        }
        val old = field("Código actual")
        val nu = field("Código nuevo (4 números)")
        box.addView(old)
        box.addView(nu)
        AlertDialog.Builder(this)
            .setTitle("Cambiar código")
            .setView(box)
            .setPositiveButton("Guardar") { _, _ ->
                val n = nu.text.toString()
                if (!Store.checkCode(this, old.text.toString())) toast("El código actual no coincide")
                else if (!Regex("\\d{4}").matches(n)) toast("El código nuevo debe tener 4 números")
                else { Store.setCode(this, n); toast("Código cambiado") }
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun phrasesDialog() {
        val et = EditText(this).apply {
            setText(Store.phrases(context).joinToString("\n"))
            minLines = 6
            gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val wrap = LinearLayout(this).apply { setPadding(dp(22), dp(8), dp(22), 0) }
        wrap.addView(et, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        AlertDialog.Builder(this)
            .setTitle("Mis frases (una por línea)")
            .setView(ScrollView(this).apply { addView(wrap) })
            .setPositiveButton("Guardar") { _, _ ->
                Store.setPhrases(this, et.text.toString().split("\n").map { it.trim() }.filter { it.isNotEmpty() })
                toast("Frases guardadas")
            }
            .setNeutralButton("Usar las de ASO") { _, _ ->
                Store.setPhrases(this, emptyList())
                toast("Frases de ASO restauradas")
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun linksDialog() {
        AlertDialog.Builder(this)
            .setTitle("Abrir enlaces en ASO")
            .setMessage(
                "Elige a ASO como navegador predeterminado para que los enlaces que tocas en otras apps " +
                        "se abran en la pestaña que les corresponde. Si la app oficial está instalada, " +
                        "Android puede seguir abriendo sus enlaces en ella."
            )
            .setPositiveButton("Abrir ajustes") { _, _ ->
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                } catch (e: Exception) {
                    toast("Abre Ajustes → Aplicaciones → Apps predeterminadas")
                }
            }
            .setNegativeButton("Cerrar", null).show()
    }

    private fun loginDialog() {
        AlertDialog.Builder(this)
            .setTitle("Inicio de sesión")
            .setMessage(
                "Cada sitio guarda tu sesión dentro de ASO, así que normalmente inicias sesión una sola vez.\n\n" +
                        "ASO no puede usar la sesión de otra app instalada: Android mantiene separados los datos de cada app.\n\n" +
                        "Para no recordar contraseñas, activa el autocompletado del teléfono (Google o Samsung Pass) " +
                        "en los ajustes del teléfono, en Contraseñas y autocompletar. " +
                        "ASO ya está preparado para que te ofrezca tus claves y llaves de acceso guardadas."
            )
            .setPositiveButton("Abrir ajustes del teléfono") { _, _ ->
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                } catch (e: Exception) {
                    toast("Abre Ajustes → Contraseñas y autocompletar")
                }
            }
            .setNegativeButton("Cerrar", null).show()
    }

    private fun proDialog() {
        AlertDialog.Builder(this)
            .setTitle("ASO Pro")
            .setMessage(
                "Próximamente, con suscripción mediante Google Play:\n\n" +
                        "• Espacios separados (Trabajo, Personal)\n" +
                        "• Paquetes de temas\n" +
                        "• Bienestar digital: límites y estadísticas por app\n\n" +
                        "Lo básico seguirá gratis y sin anuncios."
            )
            .setPositiveButton("Entendido", null).show()
    }

    private fun choosePreset() {
        val names = PRESETS.map { "${it.ico}  ${it.name}" } + "🌐  Personalizada…"
        AlertDialog.Builder(this)
            .setTitle("Agregar aplicación")
            .setItems(names.toTypedArray()) { _, which ->
                val p = if (which < PRESETS.size) PRESETS[which] else Preset("", "https://", PALETTE[0], "🌐")
                editor(newItem(p), true)
            }.show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setMessage("¿Volver a Facebook, Instagram, TikTok y Spotify con sus colores originales?")
            .setPositiveButton("Restablecer") { _, _ -> items = Store.defaults(); persist() }
            .setNegativeButton("Cancelar", null).show()
    }

    // -------------------------------------------------------------- editor de app

    private fun onImagePicked(uri: Uri) {
        try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var sample = 1
            while (minOf(o.outWidth, o.outHeight) / (sample * 2) >= 256) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val src = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (src == null) { toast("No se pudo leer la imagen"); return }
            val m = minOf(src.width, src.height)
            val sq = Bitmap.createBitmap(src, (src.width - m) / 2, (src.height - m) / 2, m, m)
            edBmp = Bitmap.createScaledBitmap(sq, 96, 96, true)
            edClear = false
            edPreview?.setImageBitmap(edBmp)
        } catch (e: Exception) {
            toast("No se pudo leer la imagen")
        }
    }

    private fun editor(item: AppItem, isNew: Boolean) {
        edBmp = null
        edClear = false
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), 0)
        }
        val file = File(File(filesDir, "icons"), item.id + ".png")

        // icono: vista previa + galería
        val preview = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        edPreview = preview
        fun showPreview() {
            val b = edBmp
            when {
                b != null -> preview.setImageBitmap(b)
                item.img && !edClear && file.exists() -> preview.setImageBitmap(BitmapFactory.decodeFile(file.absolutePath))
                logoRes(item.logo) != 0 -> preview.setImageResource(logoRes(item.logo))
                else -> preview.setImageDrawable(null)
            }
        }
        showPreview()
        val iconRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        iconRow.addView(preview, LinearLayout.LayoutParams(dp(48), dp(48)))
        iconRow.addView(pill("Elegir de la galería") { pickImage.launch("image/*") },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = dp(12) })
        iconRow.addView(pill("Quitar") { edBmp = null; edClear = true; showPreview() },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = dp(8) })

        val ico = EditText(this).apply { hint = "…o un emoji o una letra"; setText(item.ico); setSingleLine() }
        val name = EditText(this).apply { hint = "Nombre"; setText(item.name); setSingleLine() }
        val url = EditText(this).apply {
            hint = "https://…"; setText(item.url); setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        val hex = EditText(this).apply { hint = "#RRGGBB"; setText(hexOf(item.color)); setSingleLine() }
        val dotPrev = View(this)
        fun paint(c: Int) {
            dotPrev.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
        }
        paint(item.color)
        hex.doAfterTextChanged { parseHex(it.toString())?.let { c -> paint(c) } }

        val hexRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        hexRow.addView(hex, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        hexRow.addView(dotPrev, LinearLayout.LayoutParams(dp(28), dp(28)).apply { leftMargin = dp(12) })

        val palRow = LinearLayout(this)
        PALETTE.forEach { c ->
            val d = View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
                setOnClickListener { hex.setText(hexOf(c)) }
            }
            palRow.addView(d, LinearLayout.LayoutParams(dp(34), dp(34)).apply { setMargins(dp(4), dp(8), dp(4), dp(8)) })
        }
        val palScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(palRow)
        }
        val desktop = CheckBox(this).apply { text = "Forzar modo escritorio en esta pestaña"; isChecked = item.desktop }

        box.addView(iconRow)
        box.addView(ico)
        box.addView(name)
        box.addView(url)
        box.addView(TextView(this).apply { text = "Color de la pestaña"; setPadding(0, dp(12), 0, 0) })
        box.addView(hexRow)
        box.addView(palScroll)
        box.addView(desktop)

        AlertDialog.Builder(this)
            .setTitle(if (isNew) "Nueva aplicación" else "Editar aplicación")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Guardar") { _, _ ->
                val n = name.text.toString().trim()
                var u = url.text.toString().trim()
                if (n.isEmpty() || u.isEmpty() || u == "https://") {
                    toast("Falta el nombre o el enlace")
                    return@setPositiveButton
                }
                if (!u.startsWith("http")) u = "https://$u"
                val newIco = ico.text.toString().trim().ifEmpty { "🌐" }
                if (newIco != item.ico) item.logo = null
                item.ico = newIco
                item.name = n
                item.url = u
                item.color = parseHex(hex.text.toString()) ?: item.color
                item.desktop = desktop.isChecked
                val b = edBmp
                if (b != null) {
                    file.parentFile?.mkdirs()
                    file.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    item.img = true
                } else if (edClear) {
                    item.img = false
                    file.delete()
                }
                if (isNew) items.add(item)
                persist()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
