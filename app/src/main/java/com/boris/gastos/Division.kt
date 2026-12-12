package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Dividir una cuenta: mi parte queda como gasto y lo de los demás pasa a "Por cobrar". */
object Division {
    private const val TEMA = android.R.style.Theme_DeviceDefault_Dialog_Alert

    private class Fila(val nombre: AutoCompleteTextView, val monto: EditText?, val vista: View)

    fun iniciar(act: Activity, base: Movimiento, alTerminar: (Boolean) -> Unit) {
        var decidido = false
        val d = AlertDialog.Builder(act, TEMA)
            .setTitle("Dividir ${Fmt.money(base.monto)}")
            .setMessage("¿Se divide en partes iguales?")
            .setPositiveButton("Sí, iguales") { _, _ -> decidido = true; iguales(act, base, alTerminar) }
            .setNegativeButton("No, montos distintos") { _, _ -> decidido = true; distintos(act, base, alTerminar) }
            .setNeutralButton("Cancelar", null)
            .create()
        d.setOnDismissListener { if (!decidido) alTerminar(false) }
        d.show()
    }

    // ---------- helpers ----------
    private fun dp(c: Context, v: Int) = Ui.dp(c, v)

    private fun leer(e: EditText?): Double? {
        val t = e?.text?.toString()?.trim() ?: return null
        return t.toDoubleOrNull() ?: t.replace(",", ".").toDoubleOrNull()
    }

    private fun nombreCampo(ctx: Context, act: Activity, hint: String): AutoCompleteTextView {
        val a = AutoCompleteTextView(ctx)
        a.hint = hint
        a.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        a.threshold = 1
        a.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_dropdown_item_1line, Deudas.nombres(act)))
        return a
    }

    private fun centavos(v: Double) = (v * 100).roundToLong()

    /** Guarda la división. Devuelve el id del préstamo (para compartir la cuenta) o null. */
    private fun guardar(act: Activity, base: Movimiento, miParte: Double, otros: List<Pair<String, Double>>): Long? {
        val ahora = System.currentTimeMillis()
        if (miParte > 0.005) Store.add(act, base.copy(id = ahora, monto = miParte))
        val totalOtros = otros.sumOf { it.second }
        if (totalOtros > 0.005) {
            val idPrestamo = ahora + 1
            val concepto = base.nota.ifBlank { base.categoria }
            Store.add(act, Movimiento(idPrestamo, "prestamo", totalOtros, base.categoria, concepto, base.fecha, base.fuente))
            for ((n, m) in otros) Deudas.agregarCargo(act, n, concepto, m, base.fecha, idPrestamo)
            return idPrestamo
        }
        return null
    }

    // ---------- compartir la cuenta completa ----------

    private fun miNombre(ctx: Context) =
        ctx.getSharedPreferences("gastos", Context.MODE_PRIVATE).getString("miNombre", "") ?: ""

    /** Mensaje con el detalle de toda la cuenta: total, entre cuántos y cuánto le toca a cada quien. */
    fun mensajeCuenta(ctx: Context, idPrestamo: Long): String? {
        val movs = Store.all(ctx)
        val prestamo = movs.firstOrNull { it.id == idPrestamo && it.tipo == "prestamo" } ?: return null
        val mia = movs.firstOrNull { it.id == idPrestamo - 1 && it.tipo == "gasto" }?.monto ?: 0.0
        val otros = Deudas.personasDeMovimiento(ctx, idPrestamo)
        val partes = mutableListOf<Pair<String, Double>>()
        val yo = miNombre(ctx).ifBlank { "Yo" }
        if (mia > 0.005) partes.add(Pair("$yo (yo)", mia))
        partes.addAll(otros)
        val total = partes.sumOf { it.second }
        val df = java.text.SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val iguales = partes.size > 1 && partes.all { abs(it.second - partes[0].second) < 0.015 }

        val sb = StringBuilder()
        sb.append("🧾 *Cuenta: ${prestamo.nota.ifBlank { prestamo.categoria }}*\n")
        sb.append("📅 ${df.format(java.util.Date(prestamo.fecha))}\n")
        sb.append("💵 Total: *${Fmt.money(total)}* entre *${partes.size} personas*\n")
        sb.append("💳 Pagó: $yo\n\n")
        sb.append("*Lo que le toca a cada quien:*\n")
        for ((n, m) in partes) sb.append("• $n: *${Fmt.money(m)}*\n")
        sb.append("\n")
        if (iguales) sb.append("_Partes iguales: ${Fmt.money(partes[0].second)} cada uno._\n")
        sb.append("✅ Suma de todas las partes: ${Fmt.money(total)} (el total exacto de la cuenta, nada extra).\n")
        sb.append("\n¡Gracias! 🙌")
        return sb.toString()
    }

    fun compartir(act: Activity, idPrestamo: Long) {
        val enviar = {
            val txt = mensajeCuenta(act, idPrestamo)
            if (txt != null) {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(android.content.Intent.EXTRA_TEXT, txt)
                act.startActivity(android.content.Intent.createChooser(i, "Compartir la cuenta"))
            }
        }
        if (miNombre(act).isNotBlank()) { enviar(); return }
        // La primera vez pide el nombre para que en el mensaje salga quién pagó
        val b = AlertDialog.Builder(act, TEMA)
        val e = EditText(b.context)
        e.hint = "Tu nombre"
        e.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        val c = LinearLayout(b.context); c.setPadding(dp(act, 20), dp(act, 8), dp(act, 20), 0); c.addView(e)
        b.setTitle("¿Cómo te llamas?").setMessage("Sale en el mensaje como quien pagó la cuenta.").setView(c)
            .setPositiveButton("Listo") { _, _ ->
                act.getSharedPreferences("gastos", Context.MODE_PRIVATE).edit()
                    .putString("miNombre", e.text.toString().trim()).apply()
                enviar()
            }
            .setNegativeButton("Saltar") { _, _ -> enviar() }
            .show()
    }

    /** Después de dividir: ofrece mandar el detalle a todos. */
    private fun ofrecerCompartir(act: Activity, idPrestamo: Long, despues: () -> Unit) {
        val d = AlertDialog.Builder(act, TEMA)
            .setTitle("Cuenta dividida ✓")
            .setMessage("¿Quieres mandar el detalle a todos por WhatsApp? Puedes escoger varios contactos o el grupo, y todos verán el total y cuánto le tocó a cada quien.")
            .setPositiveButton("Compartir") { _, _ -> compartir(act, idPrestamo) }
            .setNegativeButton("Ahora no", null)
            .create()
        d.setOnDismissListener { despues() }
        d.show()
    }

    // ---------- partes iguales ----------
    private fun iguales(act: Activity, base: Movimiento, alTerminar: (Boolean) -> Unit) {
        val builder = AlertDialog.Builder(act, TEMA)
        val ctx = builder.context
        val cont = LinearLayout(ctx)
        cont.orientation = LinearLayout.VERTICAL
        cont.setPadding(dp(ctx, 20), dp(ctx, 8), dp(ctx, 20), dp(ctx, 8))

        val lblN = TextView(ctx); lblN.text = "¿Entre cuántas personas en total?"
        cont.addView(lblN)
        val n = EditText(ctx)
        n.inputType = InputType.TYPE_CLASS_NUMBER
        n.setText("2")
        cont.addView(n)
        val yo = CheckBox(ctx)
        yo.text = "Me incluyo yo (mi parte queda como mi gasto)"
        yo.isChecked = true
        cont.addView(yo)
        val cadaUno = TextView(ctx)
        cadaUno.textSize = 16f
        cadaUno.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4))
        cont.addView(cadaUno)
        val lblNombres = TextView(ctx); lblNombres.text = "¿Quiénes te deben?"
        cont.addView(lblNombres)
        val filas = LinearLayout(ctx)
        filas.orientation = LinearLayout.VERTICAL
        cont.addView(filas)
        val campos = mutableListOf<AutoCompleteTextView>()

        fun reconstruir() {
            val total = (n.text.toString().toIntOrNull() ?: 0).coerceIn(0, 50)
            val otros = if (yo.isChecked) total - 1 else total
            cadaUno.text = if (total > 0) "Cada uno: ${Fmt.money(base.monto / total)}" else ""
            val previos = campos.map { it.text.toString() }
            filas.removeAllViews(); campos.clear()
            for (i in 0 until otros.coerceAtLeast(0)) {
                val c = nombreCampo(ctx, act, "Persona ${i + 1}")
                if (i < previos.size) c.setText(previos[i])
                filas.addView(c); campos.add(c)
            }
        }
        reconstruir()
        n.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { reconstruir() }
        })
        yo.setOnCheckedChangeListener { _, _ -> reconstruir() }

        val scroll = ScrollView(ctx); scroll.addView(cont)
        var guardado = false
        var idCompartir: Long? = null
        val dlg = builder.setTitle("Partes iguales · ${Fmt.money(base.monto)}").setView(scroll)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val total = n.text.toString().toIntOrNull() ?: 0
                val nombres = campos.map { it.text.toString().trim() }
                when {
                    total < 1 || (yo.isChecked && total < 2) -> n.error = "Mínimo ${if (yo.isChecked) 2 else 1}"
                    nombres.any { it.isEmpty() } -> campos.first { it.text.toString().isBlank() }.error = "Escribe el nombre"
                    else -> {
                        // Reparte en centavos exactos; lo que sobra por redondeo queda en mi parte (o en el último)
                        val cent = centavos(base.monto)
                        val cuota = cent / total
                        val resto = cent - cuota * total
                        val otros = nombres.mapIndexed { i, nom ->
                            val extra = if (!yo.isChecked && i == nombres.size - 1) resto else 0L
                            Pair(nom, (cuota + extra) / 100.0)
                        }
                        val mia = if (yo.isChecked) (cuota + resto) / 100.0 else 0.0
                        idCompartir = guardar(act, base, mia, otros)
                        guardado = true
                        dlg.dismiss()
                    }
                }
            }
        }
        dlg.setOnDismissListener {
            val id = idCompartir
            if (guardado && id != null) ofrecerCompartir(act, id) { alTerminar(true) } else alTerminar(guardado)
        }
        dlg.show()
    }

    // ---------- montos distintos ----------
    private fun distintos(act: Activity, base: Movimiento, alTerminar: (Boolean) -> Unit) {
        val builder = AlertDialog.Builder(act, TEMA)
        val ctx = builder.context
        val cont = LinearLayout(ctx)
        cont.orientation = LinearLayout.VERTICAL
        cont.setPadding(dp(ctx, 20), dp(ctx, 8), dp(ctx, 20), dp(ctx, 8))

        val estado = TextView(ctx)
        estado.textSize = 14f
        estado.setPadding(0, 0, 0, dp(ctx, 8))
        cont.addView(estado)

        val yo = CheckBox(ctx)
        yo.text = "Me incluyo yo (mi parte queda como mi gasto)"
        yo.isChecked = true
        cont.addView(yo)
        val miParte = EditText(ctx)
        miParte.hint = "Mi parte ($)"
        miParte.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        cont.addView(miParte)

        val lbl = TextView(ctx); lbl.text = "¿Quiénes te deben y cuánto?"
        lbl.setPadding(0, dp(ctx, 10), 0, 0)
        cont.addView(lbl)
        val filas = LinearLayout(ctx)
        filas.orientation = LinearLayout.VERTICAL
        cont.addView(filas)
        val lista = mutableListOf<Fila>()

        fun recalcular() {
            val asignado = (if (yo.isChecked) leer(miParte) ?: 0.0 else 0.0) + lista.sumOf { leer(it.monto) ?: 0.0 }
            val dif = base.monto - asignado
            if (abs(dif) < 0.005) {
                estado.text = "✓ La cuenta cuadra: ${Fmt.money(asignado)} de ${Fmt.money(base.monto)}"
                estado.setTextColor(Ui.VERDE)
            } else {
                estado.text = "Asignado ${Fmt.money(asignado)} de ${Fmt.money(base.monto)} · " +
                    (if (dif > 0) "faltan ${Fmt.money(dif)}" else "te pasaste ${Fmt.money(-dif)}")
                estado.setTextColor(Ui.ROJO)
            }
        }
        val vigilante = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { recalcular() }
        }
        miParte.addTextChangedListener(vigilante)
        yo.setOnCheckedChangeListener { _, ok ->
            miParte.visibility = if (ok) View.VISIBLE else View.GONE
            recalcular()
        }

        fun agregarFila() {
            val f = LinearLayout(ctx)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            val nom = nombreCampo(ctx, act, "Nombre")
            val mon = EditText(ctx)
            mon.hint = "$"
            mon.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            mon.addTextChangedListener(vigilante)
            val quitar = TextView(ctx)
            quitar.text = "✕"
            quitar.textSize = 18f
            quitar.setPadding(dp(ctx, 10), 0, dp(ctx, 4), 0)
            f.addView(nom, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f))
            f.addView(mon, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            f.addView(quitar)
            val fila = Fila(nom, mon, f)
            quitar.setOnClickListener {
                filas.removeView(f); lista.remove(fila); recalcular()
            }
            filas.addView(f); lista.add(fila)
        }
        agregarFila()
        val mas = Button(ctx)
        mas.text = "+ Agregar persona"
        mas.isAllCaps = false
        mas.setOnClickListener { agregarFila() }
        cont.addView(mas)
        recalcular()

        val scroll = ScrollView(ctx); scroll.addView(cont)
        var guardado = false
        var idCompartir: Long? = null
        val dlg = builder.setTitle("Montos por persona · ${Fmt.money(base.monto)}").setView(scroll)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val mia = if (yo.isChecked) leer(miParte) ?: 0.0 else 0.0
                val otros = lista.map { Pair(it.nombre.text.toString().trim(), leer(it.monto) ?: 0.0) }
                val asignado = mia + otros.sumOf { it.second }
                val malNombre = lista.firstOrNull { it.nombre.text.toString().isBlank() }
                val malMonto = lista.firstOrNull { (leer(it.monto) ?: 0.0) <= 0.0 }
                when {
                    lista.isEmpty() -> { estado.text = "Agrega al menos una persona"; estado.setTextColor(Ui.ROJO) }
                    malNombre != null -> malNombre.nombre.error = "Escribe el nombre"
                    malMonto != null -> malMonto.monto?.error = "Monto inválido"
                    yo.isChecked && mia <= 0.0 -> miParte.error = "Escribe tu parte o desmarca \"Me incluyo\""
                    abs(base.monto - asignado) >= 0.005 -> {
                        recalcular()
                        val dif = base.monto - asignado
                        AlertDialog.Builder(act, TEMA)
                            .setTitle("La cuenta no cuadra")
                            .setMessage(
                                "El gasto es de ${Fmt.money(base.monto)} pero asignaste ${Fmt.money(asignado)}. " +
                                    (if (dif > 0) "Faltan ${Fmt.money(dif)} por repartir." else "Te pasaste por ${Fmt.money(-dif)}.")
                            )
                            .setPositiveButton("Revisar", null).show()
                    }
                    else -> {
                        idCompartir = guardar(act, base, mia, otros)
                        guardado = true
                        dlg.dismiss()
                    }
                }
            }
        }
        dlg.setOnDismissListener {
            val id = idCompartir
            if (guardado && id != null) ofrecerCompartir(act, id) { alTerminar(true) } else alTerminar(guardado)
        }
        dlg.show()
    }

    @Suppress("unused")
    private fun fmt(v: Double) = String.format(Locale.US, "%.2f", v)
}
