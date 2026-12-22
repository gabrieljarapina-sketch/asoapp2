package com.aso.app

import android.app.Application

class AsoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Aplica el tema elegido antes de abrir cualquier pantalla (evita que la app se recargue sola).
        Store.applyNight(Store.dark(this))
    }
}
