package com.boris.gastos

import android.app.Activity
import android.os.Bundle

/** Se abre desde el botón + del widget: solo muestra el diálogo de gasto, sin abrir la app. */
class QuickAddActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Dialogos.agregar(this, "gasto", Store.monthKey(System.currentTimeMillis())) { finish() }
    }
}
