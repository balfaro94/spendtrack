package com.boris.gastos

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Configuración: todo lo que antes estaba en el menú. */
class ConfigActivity : Activity() {

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.ventana(this)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(32))
        scroll.addView(root)
        setContentView(scroll)

        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val atras = texto("‹", 26f, Ui.TXT, true)
        atras.setPadding(dp(4), 0, dp(14), 0)
        atras.setOnClickListener { finish() }
        cab.addView(atras)
        cab.addView(texto("Configuración", 22f, Ui.TXT, true))
        root.addView(cab)

        seccion(root, "TU DINERO")
        val g1 = grupo(root)
        opcion(g1, "💳", "Fuentes y tarjetas", "Efectivo, cuentas y tarjetas de crédito con su tope y apodos", FuentesActivity::class.java)
        opcion(g1, "🏷️", "Categorías y metas", "Crea categorías y ponles un tope de gasto mensual", CategoriasActivity::class.java)
        opcion(g1, "🔁", "Pagos automáticos", "Internet, luz, seguros… con aviso el día que toca", PagosAutoActivity::class.java)
        opcion(g1, "🤝", "Por cobrar", "Quién te debe, abonos y compartir por WhatsApp", DeudoresActivity::class.java)

        seccion(root, "TÚ")
        val g0 = grupo(root)
        val nombreActual = getSharedPreferences("gastos", MODE_PRIVATE).getString("miNombre", "") ?: ""
        opcion(g0, "🙂", "Tu nombre", if (nombreActual.isBlank()) "Sale en los mensajes de cuentas divididas" else nombreActual, null) {
            val b = android.app.AlertDialog.Builder(this, Ui.temaDialogo)
            val e = android.widget.EditText(b.context)
            e.setText(nombreActual)
            e.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
            val c = LinearLayout(b.context); c.setPadding(dp(20), dp(8), dp(20), 0); c.addView(e)
            b.setTitle("Tu nombre").setView(c)
                .setPositiveButton("Guardar") { _, _ ->
                    getSharedPreferences("gastos", MODE_PRIVATE).edit().putString("miNombre", e.text.toString().trim()).apply()
                    recreate()
                }.setNegativeButton("Cancelar", null).show()
        }

        val temas = listOf("oscuro" to "Oscuro", "claro" to "Claro", "auto" to "Automático (claro de día, oscuro de noche)", "rosa" to "Rosa pastel 🌸")
        val actual = Ui.temaGuardado(this)
        opcion(g0, "🎨", "Tema", temas.firstOrNull { it.first == actual }?.second ?: "Oscuro", null) {
            android.app.AlertDialog.Builder(this, Ui.temaDialogo)
                .setTitle("Elige el tema")
                .setSingleChoiceItems(temas.map { it.second }.toTypedArray(), temas.indexOfFirst { it.first == actual }) { dlg, i ->
                    getSharedPreferences("gastos", MODE_PRIVATE).edit().putString("tema", temas[i].first).apply()
                    dlg.dismiss()
                    GastosWidget.refresh(this)
                    recreate()
                }
                .setNegativeButton("Cancelar", null).show()
        }

        val auto = Store.arrastreAutomatico(this)
        opcion(g0, "📅", "Saldo del mes anterior", if (auto) "Automático: lo que sobra pasa solo al mes siguiente" else "Manual: te pregunto al empezar cada mes", null) {
            getSharedPreferences("gastos", MODE_PRIVATE).edit().putBoolean("arrastreAuto", !auto).apply()
            android.widget.Toast.makeText(this, if (auto) "Ahora te preguntaré cada mes" else "Ahora pasa solo cada mes", android.widget.Toast.LENGTH_SHORT).show()
            recreate()
        }

        val on = Semanal.activo(this)
        opcion(g0, "🗓️", "Avisos de los domingos", if (on) "Activados: resumen de tu semana y cobros pendientes" else "Desactivados", null) {
            Semanal.activar(this, !on)
            android.widget.Toast.makeText(this, if (!on) "Avisos semanales activados" else "Avisos semanales desactivados", android.widget.Toast.LENGTH_SHORT).show()
            recreate()
        }

        seccion(root, "HERRAMIENTAS")
        val g2 = grupo(root)
        opcion(g2, "🎤", "Asistente de voz", "Registra diciendo \"gasté 10 en efectivo en almuerzo\"", VozActivity::class.java)
        opcion(g2, "💾", "Respaldo", "Guarda o restaura tus datos en el teléfono", RespaldoActivity::class.java)

        seccion(root, "AYUDA")
        val g3 = grupo(root)
        opcion(g3, "📖", "Ver la guía otra vez", "Te señala en la pantalla dónde está cada cosa", null) {
            getSharedPreferences("gastos", MODE_PRIVATE).edit().putBoolean("verGuia", true).apply()
            finish()
        }
        opcion(g3, "📚", "Guía con ejemplos", "Explicación detallada con ejemplos de cada función", TourActivity::class.java)

        if (Licencia.esAdmin(this)) {
            seccion(root, "ADMINISTRADOR")
            val g4 = grupo(root)
            opcion(g4, "🔑", "Activar teléfonos", "Genera el código de activación de quien te escriba", AdminActivity::class.java)
        }

        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "" }
        val v = texto("Mis Gastos · versión $version", 12f, Ui.SUB)
        v.gravity = Gravity.CENTER
        v.setPadding(0, dp(24), 0, 0)
        root.addView(v, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun texto(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s; t.textSize = size; t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun seccion(root: LinearLayout, s: String) {
        val t = texto(s, 12f, Ui.SUB, true)
        t.letterSpacing = 0.1f
        t.setPadding(dp(6), dp(22), 0, dp(8))
        root.addView(t)
    }

    private fun grupo(root: LinearLayout): LinearLayout {
        val g = LinearLayout(this)
        g.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(Ui.CARD)
        bg.cornerRadius = dp(16).toFloat()
        g.background = bg
        g.setPadding(dp(4), dp(4), dp(4), dp(4))
        root.addView(g, LinearLayout.LayoutParams(MATCH, WRAP))
        return g
    }

    private fun opcion(g: LinearLayout, icono: String, titulo: String, detalle: String, destino: Class<*>?, accion: (() -> Unit)? = null) {
        val f = LinearLayout(this)
        f.orientation = LinearLayout.HORIZONTAL
        f.gravity = Gravity.CENTER_VERTICAL
        f.setPadding(dp(12), dp(14), dp(12), dp(14))
        val ic = texto(icono, 22f, Ui.TXT)
        ic.gravity = Gravity.CENTER
        f.addView(ic, LinearLayout.LayoutParams(dp(40), WRAP))
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(10), 0, 0, 0)
        col.addView(texto(titulo, 16f, Ui.TXT, true))
        col.addView(texto(detalle, 12f, Ui.SUB))
        f.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        f.addView(texto("›", 22f, Ui.SUB))
        f.setOnClickListener { if (accion != null) accion() else if (destino != null) startActivity(Intent(this, destino)) }
        g.addView(f)
    }
}
