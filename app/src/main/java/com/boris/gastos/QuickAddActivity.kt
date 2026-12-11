package com.boris.gastos

import android.app.Activity
import android.os.Bundle

/** Se abre desde el botón + del widget: solo muestra el diálogo de gasto o ingreso, sin abrir la app. */
class QuickAddActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tipo = intent.getStringExtra("tipo") ?: "gasto"
        val fuente = intent.getStringExtra("fuente")?.takeIf { it.isNotEmpty() }
        Dialogos.agregar(this, tipo, Store.monthKey(System.currentTimeMillis()), fuentePre = fuente) { finish() }
    }
}
