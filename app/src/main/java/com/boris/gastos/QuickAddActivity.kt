package com.boris.gastos

import android.app.Activity
import android.os.Bundle

/** Se abre desde el botón + del widget: solo muestra el diálogo de gasto o ingreso, sin abrir la app. */
class QuickAddActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Modo.practica = false   // desde los widgets siempre se registra en la cuenta real
        Ui.aplicar(this)
        if (!Licencia.activada(this)) {
            startActivity(android.content.Intent(this, ActivacionActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            finish(); return
        }
        val tipo = intent.getStringExtra("tipo") ?: "gasto"
        val fuente = intent.getStringExtra("fuente")?.takeIf { it.isNotEmpty() }
        Dialogos.agregar(this, tipo, Store.monthKey(System.currentTimeMillis()), fuentePre = fuente) { finish() }
    }
}
