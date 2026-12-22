package com.aso.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.util.UUID

class MainActivity : AppCompatActivity() {

    companion object {
        /** Evita pedir el código justo después de cambiar el tema desde Ajustes. */
        var skipLockOnce = false
    }

    private val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private lateinit var root: FrameLayout
    private lateinit var container: FrameLayout
    private lateinit var tabsRow: LinearLayout
    private lateinit var topSpacer: View
    private lateinit var bottomSpacer: View
    private lateinit var addrView: TextView
    private lateinit var accentLine: View
    private lateinit var btnBack: TextView
    private lateinit var btnFwd: TextView
    private lateinit var micBtn: ImageView
    private lateinit var lockView: LinearLayout

    private var items = mutableListOf<AppItem>()
    private val webs = HashMap<String, WebView>()
    private val sigs = HashMap<String, String>()
    private var currentId: String? = null
    private var pendingLink: Uri? = null
    private var customView: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null

    private var uiSig = ""
    private var pin = ""
    private var lockPhrase = ""
    private var stoppedAt = 0L
    private var internalNav = false

    private var recorder: MediaRecorder? = null
    private var tapPending = false
    private val handler = Handler(Looper.getMainLooper())
    private val micPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startRec() else toast("Sin permiso de micrófono")
    }

    private fun isDesk(i: AppItem) = i.desktop || Store.desktopView(this)
    private fun fit(i: AppItem, url: String) = if (isDesk(i)) url else mobileUrl(url)
    private fun sigOf(i: AppItem) = i.url + "|" + isDesk(i)
    private fun currentWeb(): WebView? = currentId?.let { webs[it] }
    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    override fun onCreate(savedInstanceState: Bundle?) {
        Store.applyNight(Store.dark(this))
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !Store.dark(this@MainActivity)
            isAppearanceLightNavigationBars = !Store.dark(this@MainActivity)
        }
        uiSig = Store.uiSig(this)
        buildUi()
        currentId = Store.lastTab(this)
        readIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBack()
        })

        if (Store.lockOn(this) && !skipLockOnce) showLock()
        skipLockOnce = false
    }

    // ---------------------------------------------------------------- interfaz

    private fun glyph(t: String, size: Float = 18f, onClick: () -> Unit) = TextView(this).apply {
        text = t
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(Th.ink(context))
        minWidth = dp(40)
        minHeight = dp(40)
        setOnClickListener { onClick() }
    }

    private fun iconBtn(res: Int, onClick: () -> Unit) = ImageView(this).apply {
        setImageResource(res)
        setColorFilter(Th.ink(context))
        setPadding(dp(11), dp(11), dp(11), dp(11))
        setOnClickListener { onClick() }
    }

    private fun buildUi() {
        val ink = Th.ink(this)
        root = FrameLayout(this).apply { setBackgroundColor(Th.bg(context)) }
        val main = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        topSpacer = View(this).apply { setBackgroundColor(Th.card(context)) }
        main.addView(topSpacer, LinearLayout.LayoutParams(MATCH_PARENT, 0))

        // barra superior: atrás, adelante, recargar, dirección, buscar, enviar
        val tb = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Th.card(context))
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        btnBack = glyph("←") { goBack() }
        btnFwd = glyph("→") { currentWeb()?.let { if (it.canGoForward()) it.goForward() } }
        tb.addView(btnBack)
        tb.addView(btnFwd)
        tb.addView(glyph("⟳") { currentWeb()?.reload() })
        addrView = TextView(this).apply {
            textSize = 13f
            setTextColor(ink)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = box(Th.bg(context), Th.line(context))
        }
        tb.addView(addrView, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            setMargins(dp(6), 0, dp(6), 0)
        })
        tb.addView(glyph("🔍") { searchDialog() })
        tb.addView(glyph("📨") { sendDialog() })
        main.addView(tb, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        accentLine = View(this).apply { pivotX = 0f }
        main.addView(accentLine, LinearLayout.LayoutParams(MATCH_PARENT, dp(3)))

        container = FrameLayout(this).apply { setBackgroundColor(Th.bg(context)) }
        main.addView(container, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        // barra inferior: pestañas, +, atrás tipo Android, micrófono, ajustes
        val barRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            setBackgroundColor(Th.bar(context))
        }
        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        tabsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scroll.addView(tabsRow, ViewGroup.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
        barRow.addView(scroll, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        barRow.addView(glyph("+", 24f) { addDialog() }, LinearLayout.LayoutParams(dp(44), MATCH_PARENT))
        barRow.addView(iconBtn(R.drawable.ic_back_tri) { goBack() }, LinearLayout.LayoutParams(dp(44), MATCH_PARENT))
        micBtn = iconBtn(R.drawable.ic_mic) { onMicTap() }
        micBtn.contentDescription = "1 toque: nota de voz · 2 toques: captura"
        barRow.addView(micBtn, LinearLayout.LayoutParams(dp(44), MATCH_PARENT))
        barRow.addView(glyph("⚙", 24f) { openSettings() }.apply {
            setTextColor(Th.mute(context))
            contentDescription = "Ajustes"
        }, LinearLayout.LayoutParams(dp(48), MATCH_PARENT))
        main.addView(barRow, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)))

        bottomSpacer = View(this).apply { setBackgroundColor(Th.bar(context)) }
        main.addView(bottomSpacer, LinearLayout.LayoutParams(MATCH_PARENT, 0))

        root.addView(main, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        lockView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Th.bg(context))
            visibility = View.GONE
            isClickable = true
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        root.addView(lockView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val withIme = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            topSpacer.layoutParams.height = bars.top
            bottomSpacer.layoutParams.height = withIme.bottom
            topSpacer.requestLayout()
            bottomSpacer.requestLayout()
            lockView.setPadding(dp(24), bars.top + dp(24), dp(24), withIme.bottom + dp(24))
            insets
        }
    }

    // ---------------------------------------------------------- ciclo de vida

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_VIEW && i.data != null) pendingLink = i.data
    }

    override fun onResume() {
        super.onResume()
        if (uiSig != Store.uiSig(this)) {
            skipLockOnce = true
            recreate()
            return
        }
        reload()
        pendingLink?.let { openLink(it); pendingLink = null }
        val away = SystemClock.elapsedRealtime() - stoppedAt
        if (!internalNav && stoppedAt > 0 && away > 20000 && Store.lockOn(this) &&
            lockView.visibility != View.VISIBLE
        ) showLock()
        internalNav = false
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
        if (recorder != null) stopRec()
    }

    override fun onDestroy() {
        webs.values.forEach { it.destroy() }
        webs.clear()
        super.onDestroy()
    }

    private fun openSettings() {
        internalNav = true
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    // ----------------------------------------------------------------- pestañas

    private fun reload() {
        items = Store.load(this)
        for (id in webs.keys.toList()) {
            val found = items.find { it.id == id }
            if (found == null || sigs[id] != sigOf(found)) {
                webs.remove(id)?.let { w -> container.removeView(w); w.destroy() }
                sigs.remove(id)
            }
        }
        tabsRow.removeAllViews()
        items.forEach { item -> tabsRow.addView(makeTab(item), LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT)) }
        val target = items.find { it.id == currentId } ?: items.firstOrNull()
        if (target != null) select(target) else {
            for (i in 0 until container.childCount) container.getChildAt(i).visibility = View.GONE
        }
    }

    private fun makeTab(item: AppItem): View {
        val mode = Store.tabsMode(this)
        val tab = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            minimumWidth = dp(56)
            tag = item.id
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(14), 0, dp(14), 0)
        }
        if (mode != "name") content.addView(iconView(item, 24))
        if (mode != "icon") {
            content.addView(TextView(this).apply {
                text = item.name
                textSize = 13f
                maxLines = 1
                tag = "label"
                setPadding(if (mode == "both") dp(8) else 0, 0, 0, 0)
            })
        }
        tab.addView(content, LinearLayout.LayoutParams(WRAP_CONTENT, 0, 1f))
        tab.addView(View(this).apply { setBackgroundColor(item.color) }, LinearLayout.LayoutParams(MATCH_PARENT, dp(3)))
        tab.setOnClickListener { select(item) }
        tab.setOnLongClickListener { tabMenu(item); true }
        return tab
    }

    private fun styleTabs() {
        val card = Th.card(this)
        for (i in 0 until tabsRow.childCount) {
            val t = tabsRow.getChildAt(i) as LinearLayout
            val item = items[i]
            val sel = item.id == currentId
            t.setBackgroundColor(if (sel) ColorUtils.blendARGB(item.color, card, 0.86f) else Color.TRANSPARENT)
            t.findViewWithTag<TextView>("label")?.apply {
                setTextColor(if (sel) Th.ink(context) else Th.mute(context))
                setTypeface(null, if (sel) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    private fun select(item: AppItem) {
        currentId = item.id
        Store.setLastTab(this, item.id)
        for (i in 0 until container.childCount) container.getChildAt(i).visibility = View.GONE
        val w = webs.getOrPut(item.id) { createWeb(item) }
        w.visibility = View.VISIBLE
        styleTabs()
        accentLine.setBackgroundColor(item.color)
        accentLine.scaleX = 1f
        updateNav()
    }

    private fun updateNav() {
        val w = currentWeb()
        btnBack.alpha = if (w?.canGoBack() == true) 1f else 0.35f
        btnFwd.alpha = if (w?.canGoForward() == true) 1f else 0.35f
        val u = w?.url ?: ""
        addrView.text = if (u.isEmpty()) "" else "🔒 " + u.removePrefix("https://").removePrefix("http://")
    }

    private fun goBack() {
        if (lockView.visibility == View.VISIBLE) { moveTaskToBack(true); return }
        if (customView != null) { hideCustom(); return }
        val w = currentWeb()
        if (w != null && w.canGoBack()) w.goBack() else moveTaskToBack(true)
    }

    private fun tabMenu(item: AppItem) {
        AlertDialog.Builder(this)
            .setTitle(item.name)
            .setItems(arrayOf("Recargar", "Fijar al inicio", "Quitar pestaña")) { _, which ->
                when (which) {
                    0 -> webs[item.id]?.reload()
                    1 -> {
                        val l = Store.load(this)
                        val i = l.find { it.id == item.id }
                        if (i != null) { l.remove(i); l.add(0, i); Store.save(this, l); reload() }
                    }
                    else -> {
                        val l = Store.load(this)
                        l.removeAll { it.id == item.id }
                        Store.save(this, l)
                        reload()
                    }
                }
            }.show()
    }

    private fun addDialog() {
        val names = PRESETS.map { "${it.ico}  ${it.name}" } + "🌐  Personalizada…"
        AlertDialog.Builder(this)
            .setTitle("Agregar aplicación")
            .setItems(names.toTypedArray()) { _, which ->
                if (which < PRESETS.size) {
                    val n = newItem(PRESETS[which])
                    val l = Store.load(this)
                    l.add(n)
                    Store.save(this, l)
                    currentId = n.id
                    reload()
                } else {
                    internalNav = true
                    startActivity(Intent(this, SettingsActivity::class.java).putExtra("add", true))
                }
            }.show()
    }

    // ------------------------------------------------------- búsqueda y envío

    private fun searchDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val q = EditText(this).apply { hint = "Buscar…"; setSingleLine() }
        box.addView(q)
        val holder = arrayOfNulls<AlertDialog>(1)
        fun row(label: String, go: (String) -> Unit) {
            box.addView(TextView(this).apply {
                text = label
                textSize = 16f
                setPadding(dp(4), dp(12), dp(4), dp(12))
                setOnClickListener {
                    val text = q.text.toString().trim()
                    if (text.isEmpty()) toast("Escribe qué buscar") else {
                        holder[0]?.dismiss()
                        go(text)
                    }
                }
            })
        }
        if (items.size > 1) row("🔍  Buscar en todas las pestañas") { text ->
            items.forEach { i ->
                webs.getOrPut(i.id) { createWeb(i) }.loadUrl(fit(i, searchUrl(i.url, text)))
            }
            items.firstOrNull()?.let { select(it) }
        }
        items.forEach { i ->
            row("${i.ico}  Buscar en ${i.name}") { text ->
                select(i)
                webs[i.id]?.loadUrl(fit(i, searchUrl(i.url, text)))
            }
        }
        holder[0] = AlertDialog.Builder(this)
            .setTitle("Búsqueda universal")
            .setView(ScrollView(this).apply { addView(box) })
            .setNegativeButton("Cerrar", null)
            .create()
        holder[0]?.show()
    }

    private fun sendDialog() {
        val u = currentWeb()?.url
        val cur = items.find { it.id == currentId }
        if (u == null || cur == null) { toast("No hay página para enviar"); return }
        val others = items.filter { it.id != cur.id }
        if (others.isEmpty()) { toast("Necesitas otra pestaña"); return }
        val labels = others.map { "${it.ico}  ${it.name}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Enviar este enlace a…")
            .setItems(labels) { _, which ->
                val target = others[which]
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("enlace", u))
                select(target)
                webs[target.id]?.loadUrl(u)
                toast("Enlace enviado y copiado")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ------------------------------------------------ notas de voz y capturas

    private fun notesDir(): File = File(filesDir, "notes").apply { mkdirs() }

    private fun onMicTap() {
        if (recorder != null) { stopRec(); return }
        if (tapPending) {
            handler.removeCallbacksAndMessages(null)
            tapPending = false
            takeShot()
            return
        }
        tapPending = true
        handler.postDelayed({ tapPending = false; startRec() }, 320)
    }

    @Suppress("DEPRECATION")
    private fun startRec() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            micPerm.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val f = File(notesDir(), "voz_${System.currentTimeMillis()}.m4a")
        try {
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            micBtn.setColorFilter(Color.parseColor("#D13438"))
            toast("Grabando… toca 🎙 para detener")
        } catch (e: Exception) {
            f.delete()
            toast("No se pudo grabar")
        }
    }

    private fun stopRec() {
        val r = recorder ?: return
        recorder = null
        try { r.stop(); toast("Nota de voz guardada") } catch (e: Exception) { toast("La nota fue muy corta") }
        r.release()
        micBtn.setColorFilter(Th.ink(this))
    }

    private fun takeShot() {
        val v = window.decorView
        if (v.width == 0 || v.height == 0) return
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(window, bmp, { res ->
                if (res == PixelCopy.SUCCESS) {
                    val f = File(notesDir(), "cap_${System.currentTimeMillis()}.png")
                    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    toast("Captura guardada")
                } else toast("No se pudo capturar la pantalla")
            }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            toast("No se pudo capturar la pantalla")
        }
    }

    // --------------------------------------------------------- código de acceso

    private fun showLock() {
        pin = ""
        lockPhrase = Store.nextPhrase(this)
        drawLock(null)
        lockView.visibility = View.VISIBLE
    }

    private fun drawLock(err: String?) {
        val ink = Th.ink(this)
        val mute = Th.mute(this)
        lockView.removeAllViews()
        lockView.addView(TextView(this).apply { text = "💛"; textSize = 40f; gravity = Gravity.CENTER })
        lockView.addView(TextView(this).apply {
            text = lockPhrase
            textSize = 24f
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(4))
            setTypeface(typeface, Typeface.BOLD)
        })
        lockView.addView(TextView(this).apply {
            text = "Ingresa tu código para entrar a ASO"
            textSize = 13f
            setTextColor(mute)
            gravity = Gravity.CENTER
        })
        val dots = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(10))
        }
        for (k in 0 until 4) {
            val d = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setStroke(dp(2), ink)
                    setColor(if (k < pin.length) ink else Color.TRANSPARENT)
                }
            }
            dots.addView(d, LinearLayout.LayoutParams(dp(14), dp(14)).apply { setMargins(dp(6), 0, dp(6), 0) })
        }
        lockView.addView(dots)
        lockView.addView(TextView(this).apply {
            text = err ?: " "
            textSize = 13f
            setTextColor(Color.parseColor("#C42B1C"))
            gravity = Gravity.CENTER
        })
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
        for (r in rows) {
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
            for (k in r) {
                val b = TextView(this).apply {
                    text = k
                    textSize = 22f
                    gravity = Gravity.CENTER
                    setTextColor(ink)
                    if (k.isNotEmpty()) {
                        background = box(Th.card(context), Th.line(context))
                        setOnClickListener { onKey(k) }
                    }
                }
                row.addView(b, LinearLayout.LayoutParams(dp(72), dp(54)).apply {
                    setMargins(dp(5), dp(5), dp(5), dp(5))
                })
            }
            lockView.addView(row)
        }
        if (Store.isDefaultCode(this)) {
            lockView.addView(TextView(this).apply {
                text = "Código inicial: 1234 · cámbialo en Ajustes → Seguridad"
                textSize = 12f
                setTextColor(mute)
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, 0)
            })
        }
    }

    private fun onKey(k: String) {
        if (k == "⌫") pin = pin.dropLast(1) else if (pin.length < 4) pin += k
        if (pin.length == 4) {
            if (Store.checkCode(this, pin)) {
                pin = ""
                lockView.visibility = View.GONE
            } else {
                pin = ""
                drawLock("Código incorrecto")
            }
        } else drawLock(null)
    }

    // ----------------------------------------------------------------- webviews

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWeb(item: AppItem): WebView {
        val w = WebView(this)
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.javaScriptCanOpenWindowsAutomatically = true
        // Permite que el autocompletar del teléfono (Google, Samsung Pass) ofrezca contraseñas y llaves guardadas.
        w.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES

        // Quita la marca de WebView para que los sitios lo traten como un Chrome normal.
        var ua = s.userAgentString.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+ "), "")
        val desk = isDesk(item)
        if (desk) {
            ua = desktopUa
            s.useWideViewPort = true
            s.loadWithOverviewMode = true
            s.setSupportZoom(true)
            s.builtInZoomControls = true
            s.displayZoomControls = false
        }
        s.userAgentString = ua

        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)

        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val sch = request.url.scheme ?: ""
                // http(s) se queda dentro de la pestaña; esquemas raros (intent://, fb://) se ignoran.
                return !(sch == "http" || sch == "https")
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                if (view === currentWeb()) updateNav()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (view === currentWeb()) updateNav()
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (view === currentWeb()) {
                    accentLine.scaleX = if (newProgress >= 100) 1f else maxOf(0.08f, newProgress / 100f)
                }
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) { callback.onCustomViewHidden(); return }
                customView = view
                customCb = callback
                root.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                WindowCompat.getInsetsController(window, window.decorView)
                    .hide(WindowInsetsCompat.Type.systemBars())
            }

            override fun onHideCustomView() = hideCustom()
        }
        w.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val req = DownloadManager.Request(Uri.parse(url))
                req.setMimeType(mimeType)
                CookieManager.getInstance().getCookie(url)?.let { req.addRequestHeader("cookie", it) }
                req.addRequestHeader("User-Agent", userAgent)
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                req.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    URLUtil.guessFileName(url, contentDisposition, mimeType)
                )
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                toast("Descargando…")
            } catch (e: Exception) {
                toast("No se pudo descargar este archivo")
            }
        }
        w.setBackgroundColor(Th.bg(this))
        container.addView(w, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        sigs[item.id] = sigOf(item)
        w.loadUrl(fit(item, item.url))
        return w
    }

    private fun norm(h: String?) = (h ?: "").removePrefix("www.").removePrefix("m.")

    /** Abre un enlace recibido de otra app en la pestaña que le corresponde (o crea una nueva). */
    private fun openLink(uri: Uri) {
        val h = norm(uri.host)
        var target = items.find { norm(Uri.parse(it.url).host) == h }
        if (target == null) {
            val n = h.substringBefore('.').replaceFirstChar { c -> c.uppercase() }
            target = AppItem(
                UUID.randomUUID().toString(), n.ifEmpty { "Web" },
                "${uri.scheme}://${uri.host}", PALETTE[0], false, "🌐"
            )
            items.add(target)
            Store.save(this, items)
            reload()
        }
        select(target)
        webs[target.id]?.loadUrl(uri.toString())
    }

    private fun hideCustom() {
        customView?.let { root.removeView(it) }
        customView = null
        customCb?.onCustomViewHidden()
        customCb = null
        WindowCompat.getInsetsController(window, window.decorView)
            .show(WindowInsetsCompat.Type.systemBars())
    }
}
