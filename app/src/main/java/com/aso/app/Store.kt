package com.aso.app

import android.content.Context
import android.graphics.Color
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.graphics.ColorUtils
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.UUID

data class AppItem(
    val id: String,
    var name: String,
    var url: String,
    var color: Int,
    var desktop: Boolean = false,
    var ico: String = "🌐",
    var logo: String? = null,
    var img: Boolean = false
)

data class Preset(
    val name: String,
    val url: String,
    val color: Int,
    val ico: String,
    val desktop: Boolean = false,
    val logo: String? = null
)

// Las direcciones guardadas son siempre las de escritorio (www.). La versión móvil (m.) se calcula al abrir.
val PRESETS = listOf(
    Preset("Facebook", "https://www.facebook.com", 0xFF1877F2.toInt(), "👍", false, "facebook"),
    Preset("Instagram", "https://www.instagram.com", 0xFFE1306C.toInt(), "📸", false, "instagram"),
    Preset("TikTok", "https://www.tiktok.com", 0xFFFE2C55.toInt(), "🎵", false, "tiktok"),
    Preset("Spotify", "https://open.spotify.com", 0xFF1DB954.toInt(), "🎧", true, "spotify"),
    Preset("YouTube", "https://www.youtube.com", 0xFFFF0000.toInt(), "▶️", false, "youtube"),
    Preset("X (Twitter)", "https://x.com", 0xFF1D9BF0.toInt(), "✖️"),
    Preset("WhatsApp Web", "https://web.whatsapp.com", 0xFF25D366.toInt(), "💬", true, "whatsapp"),
    Preset("Telegram", "https://web.telegram.org/a/", 0xFF27A7E7.toInt(), "✈️"),
    Preset("Pinterest", "https://www.pinterest.com", 0xFFE60023.toInt(), "📌"),
    Preset("Reddit", "https://www.reddit.com", 0xFFFF4500.toInt(), "👽"),
    Preset("Twitch", "https://www.twitch.tv", 0xFF9146FF.toInt(), "🎮")
)

val PALETTE = listOf(
    0xFF1877F2, 0xFFE1306C, 0xFFFE2C55, 0xFF1DB954, 0xFFFF0000, 0xFF25D366,
    0xFF27A7E7, 0xFFE60023, 0xFFFF4500, 0xFF9146FF, 0xFFFFB300, 0xFF00BCD4
).map { it.toInt() }

/** Colores para el tema de la app (botones, selección). */
val ACCENTS = listOf(
    0xFF0067C0, 0xFF107C10, 0xFFE81123, 0xFF8E24AA,
    0xFFFF8C00, 0xFFE1306C, 0xFF00897B, 0xFF444444
).map { it.toInt() }

val PHRASES = listOf(
    "Tu sonrisa es lo más lindo de hoy.",
    "Hoy vas a lograr algo que te hará sentir orgullo.",
    "Eres más fuerte de lo que crees.",
    "Qué bueno verte por aquí.",
    "Respira hondo: todo va a salir bien.",
    "Mereces un día tan bonito como tú.",
    "Cada pequeño paso cuenta.",
    "Gracias por ser quien eres.",
    "Tu esfuerzo de hoy es la alegría de mañana.",
    "Que tu día brille tanto como tú.",
    "Confía en ti, vas muy bien.",
    "Un abrazo grande para ti.",
    "Tu luz hace mejor cada lugar.",
    "No olvides tomar agua y sonreír."
)

fun logoRes(key: String?): Int = when (key) {
    "facebook" -> R.drawable.logo_facebook
    "instagram" -> R.drawable.logo_instagram
    "tiktok" -> R.drawable.logo_tiktok
    "spotify" -> R.drawable.logo_spotify
    "whatsapp" -> R.drawable.logo_whatsapp
    "youtube" -> R.drawable.logo_youtube
    else -> 0
}

private val MOBILE_HOSTS = mapOf(
    "www.facebook.com" to "m.facebook.com",
    "www.youtube.com" to "m.youtube.com",
    "www.twitch.tv" to "m.twitch.tv"
)

/** Versión móvil (m.) del enlace cuando existe; si no, devuelve el mismo enlace. */
fun mobileUrl(url: String): String {
    for ((desk, mob) in MOBILE_HOSTS) {
        if (url.contains("://$desk")) return url.replaceFirst("://$desk", "://$mob")
    }
    return url
}

/** Enlace de búsqueda del sitio de [url] para el texto [q]. */
fun searchUrl(url: String, q: String): String {
    val e = URLEncoder.encode(q, "UTF-8")
    val h = try { URI(url).host ?: "" } catch (x: Exception) { "" }
    return when {
        "facebook.com" in h -> "https://www.facebook.com/search/top?q=$e"
        "instagram.com" in h -> "https://www.instagram.com/explore/search/?q=$e"
        "tiktok.com" in h -> "https://www.tiktok.com/search?q=$e"
        "spotify.com" in h -> "https://open.spotify.com/search/" + e.replace("+", "%20")
        "youtube.com" in h -> "https://www.youtube.com/results?search_query=$e"
        "x.com" in h -> "https://x.com/search?q=$e"
        "reddit.com" in h -> "https://www.reddit.com/search/?q=$e"
        "pinterest.com" in h -> "https://www.pinterest.com/search/pins/?q=$e"
        "twitch.tv" in h -> "https://www.twitch.tv/search?term=$e"
        else -> "https://www.google.com/search?q=" + URLEncoder.encode("$q site:$h", "UTF-8")
    }
}

fun newItem(p: Preset) =
    AppItem(UUID.randomUUID().toString(), p.name, p.url, p.color, p.desktop, p.ico, p.logo)

fun onColor(bg: Int): Int =
    if (ColorUtils.calculateLuminance(bg) > 0.55) Color.BLACK else Color.WHITE

fun visibleOnDark(c: Int): Int =
    if (ColorUtils.calculateLuminance(c) < 0.2) ColorUtils.blendARGB(c, Color.WHITE, 0.6f) else c

object Store {
    private const val KEY = "apps_v2"

    private fun sp(c: Context) = c.getSharedPreferences("aso", Context.MODE_PRIVATE)

    fun defaults(): MutableList<AppItem> = PRESETS.take(4).map { newItem(it) }.toMutableList()

    fun load(c: Context): MutableList<AppItem> {
        val s = sp(c).getString(KEY, null) ?: return defaults()
        return try {
            val arr = JSONArray(s)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val name = o.getString("name")
                val logo = o.optString("logo", "").ifEmpty { PRESETS.find { p -> p.name == name }?.logo }
                AppItem(
                    o.getString("id"), name, o.getString("url"), o.getInt("color"),
                    o.optBoolean("desktop", false), o.optString("ico", "🌐"),
                    logo, o.optBoolean("img", false)
                )
            }
        } catch (e: Exception) {
            defaults()
        }
    }

    fun save(c: Context, list: List<AppItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id); put("name", it.name); put("url", it.url)
                put("color", it.color); put("desktop", it.desktop); put("ico", it.ico)
                put("logo", it.logo ?: ""); put("img", it.img)
            })
        }
        sp(c).edit().putString(KEY, arr.toString()).apply()
    }

    fun lastTab(c: Context): String? = sp(c).getString("last", null)
    fun setLastTab(c: Context, id: String) = sp(c).edit().putString("last", id).apply()

    /** "icon", "name" o "both". */
    fun tabsMode(c: Context): String = sp(c).getString("tabs", "icon") ?: "icon"
    fun setTabsMode(c: Context, v: String) = sp(c).edit().putString("tabs", v).apply()

    fun desktopView(c: Context): Boolean = sp(c).getBoolean("desktop_view", true)
    fun setDesktopView(c: Context, v: Boolean) = sp(c).edit().putBoolean("desktop_view", v).apply()

    // ----- apariencia -----
    fun dark(c: Context): Boolean = sp(c).getBoolean("dark", false)
    fun setDark(c: Context, v: Boolean) {
        sp(c).edit().putBoolean("dark", v).apply()
        applyNight(v)
    }
    fun applyNight(v: Boolean) = AppCompatDelegate.setDefaultNightMode(
        if (v) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
    )
    fun accent(c: Context): Int = sp(c).getInt("accent", 0xFF0067C0.toInt())
    fun setAccent(c: Context, v: Int) = sp(c).edit().putInt("accent", v).apply()
    fun uiSig(c: Context): String = "${dark(c)}|${accent(c)}"

    // ----- código de acceso -----
    fun lockOn(c: Context): Boolean = sp(c).getBoolean("lock_on", true)
    fun setLockOn(c: Context, v: Boolean) = sp(c).edit().putBoolean("lock_on", v).apply()

    private fun hash(salt: String, code: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + code).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun setCode(c: Context, code: String) {
        val salt = UUID.randomUUID().toString()
        sp(c).edit().putString("salt", salt).putString("hash", hash(salt, code)).apply()
    }

    fun checkCode(c: Context, code: String): Boolean {
        val s = sp(c)
        if (s.getString("hash", null) == null) setCode(c, "1234")
        return hash(s.getString("salt", "") ?: "", code) == s.getString("hash", "")
    }

    fun isDefaultCode(c: Context): Boolean = checkCode(c, "1234")

    // ----- frases del código de acceso -----
    fun phrases(c: Context): List<String> {
        val s = sp(c).getString("phr", null)
        if (s != null) {
            try {
                val a = JSONArray(s)
                val l = List(a.length()) { a.getString(it) }.filter { it.isNotBlank() }
                if (l.isNotEmpty()) return l
            } catch (e: Exception) {
            }
        }
        return PHRASES
    }

    fun setPhrases(c: Context, list: List<String>) {
        val e = sp(c).edit()
        if (list.isEmpty()) e.remove("phr") else e.putString("phr", JSONArray(list).toString())
        e.apply()
    }

    /** Una frase distinta cada vez que se abre la app. */
    fun nextPhrase(c: Context): String {
        val l = phrases(c)
        val last = sp(c).getInt("last_phr", -1)
        var k = 0
        if (l.size > 1) {
            do { k = l.indices.random() } while (k == last)
        }
        sp(c).edit().putInt("last_phr", k).apply()
        return l[k]
    }
}
