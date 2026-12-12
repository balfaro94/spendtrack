package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** "Por cobrar": personas que me deben, sus abonos, archivar y compartir por WhatsApp. */
class DeudoresActivity : Activity() {

    private lateinit var root: LinearLayout
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val TEMA = android.R.style.Theme_DeviceDefault_Dialog_Alert
    private val NARANJA = 0xFFFFA726.toInt()
    private val abiertos = mutableSetOf<Long>()
    private val df = SimpleDateFormat("dd/MM", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.BG)
        scroll.isFillViewport = true
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(16), dp(16), dp(16), dp(32))
        scroll.addView(root)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    // ---------- helpers ----------
    private fun dp(v: Int) = Ui.dp(this, v)

    private fun texto(s: String, size: Float = 14f, color: Int = Ui.TXT, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    private fun boton(s: String, color: Int): Button {
        val b = Button(this)
        b.text = s
        b.isAllCaps = false
        b.textSize = 13f
        b.setTextColor(Ui.TXT)
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(10).toFloat()
        b.background = g
        return b
    }

    private fun tarjeta(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable()
        g.setColor(Ui.CARD)
        g.cornerRadius = dp(16).toFloat()
        l.background = g
        l.setPadding(dp(14), dp(12), dp(14), dp(12))
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(10)
        l.layoutParams = lp
        return l
    }

    private fun leer(e: EditText): Double? {
        val t = e.text.toString().trim()
        return t.toDoubleOrNull() ?: t.replace(",", ".").toDoubleOrNull()
    }

    private fun campoMonto(ctx: android.content.Context, hint: String, valor: Double?): EditText {
        val e = EditText(ctx)
        e.hint = hint
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        if (valor != null) e.setText(String.format(Locale.US, "%.2f", valor))
        return e
    }

    private fun botonFecha(ctx: android.content.Context, cal: Calendar): Button {
        val b = Button(ctx)
        val f = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        b.text = "Fecha: " + f.format(cal.time)
        b.setOnClickListener {
            DatePickerDialog(this, { _, y, m, d ->
                cal.set(y, m, d)
                b.text = "Fecha: " + f.format(cal.time)
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        return b
    }

    private fun contenedor(ctx: android.content.Context): LinearLayout {
        val c = LinearLayout(ctx)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(20), dp(8), dp(20), 0)
        return c
    }

    // ---------- pantalla ----------
    private fun render() {
        root.removeAllViews()
        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val atras = texto("‹", 26f, Ui.TXT, true)
        atras.setPadding(dp(4), 0, dp(14), 0)
        atras.setOnClickListener { finish() }
        cab.addView(atras)
        cab.addView(texto("Por cobrar", 22f, Ui.TXT, true))
        root.addView(cab)

        val todos = Deudas.ordenados(this)
        val activos = todos.filter { !it.archivado }

        val res = tarjeta()
        res.addView(texto("Total pendiente", 12f, Ui.SUB))
        res.addView(texto(Fmt.money(Deudas.totalPendiente(this)), 26f, NARANJA, true))
        res.addView(texto(if (activos.size == 1) "1 persona" else "${activos.size} personas", 12f, Ui.SUB))
        root.addView(res)

        val nueva = boton("+ Nueva deuda", Ui.ACENTO)
        nueva.textSize = 15f
        nueva.setOnClickListener { nuevaDeuda(null) }
        val lpN = LinearLayout.LayoutParams(MATCH, dp(48)); lpN.topMargin = dp(10)
        root.addView(nueva, lpN)
        root.addView(texto("Las cuentas que divides al registrar un gasto aparecen aquí solas.", 12f, Ui.SUB))

        if (todos.isEmpty()) {
            val v = tarjeta()
            v.addView(texto("Nadie te debe nada todavía 🎉", 14f, Ui.SUB))
            root.addView(v)
            return
        }
        var tituloArchivo = false
        for (d in todos) {
            if (d.archivado && !tituloArchivo) {
                tituloArchivo = true
                val t = texto("ARCHIVADOS", 12f, Ui.SUB, true)
                t.setPadding(dp(4), dp(18), 0, 0)
                root.addView(t)
            }
            root.addView(tarjetaDeudor(d))
        }
    }

    private fun tarjetaDeudor(d: Deudor): LinearLayout {
        val card = tarjeta()
        if (d.archivado) card.alpha = 0.55f
        val abierto = if (d.archivado) d.id in abiertos else d.id !in abiertos

        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        val chk = CheckBox(this)
        chk.isChecked = d.archivado
        chk.setOnClickListener { cambiarArchivo(d, chk.isChecked) }
        fila.addView(chk)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(texto(d.nombre, 16f, Ui.TXT, true))
        val sub = if (d.abonos.isEmpty()) "Total ${Fmt.money(d.total)}"
        else "Total ${Fmt.money(d.total)} · abonado ${Fmt.money(d.abonado)}"
        col.addView(texto(sub, 12f, Ui.SUB))
        fila.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        val p = d.pendiente
        fila.addView(
            if (p <= 0.005) texto("Pagado ✓", 15f, Ui.VERDE, true)
            else texto(Fmt.money(p), 17f, NARANJA, true)
        )
        fila.setOnClickListener {
            if (d.archivado) { if (!abiertos.remove(d.id)) abiertos.add(d.id) }
            else { if (!abiertos.remove(d.id)) abiertos.add(d.id) }
            render()
        }
        fila.setOnLongClickListener { opcionesPersona(d); true }
        card.addView(fila)

        if (!abierto) return card

        // Detalle
        for (c in d.cargos.sortedBy { it.fecha }) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.setPadding(dp(8), dp(6), 0, dp(6))
            val etiqueta = df.format(Date(c.fecha)) + " · " + c.concepto.ifBlank { "Sin descripción" } +
                if (c.movId != 0L) "  🧾" else ""
            f.addView(texto(etiqueta, 13f, Ui.TXT), LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(texto(Fmt.money(c.monto), 13f, Ui.TXT))
            f.setOnClickListener { editarCargo(d, c) }
            card.addView(f)
        }
        for (a in d.abonos.sortedBy { it.fecha }) {
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.setPadding(dp(8), dp(6), 0, dp(6))
            f.addView(texto(df.format(Date(a.fecha)) + " · Abono", 13f, Ui.VERDE), LinearLayout.LayoutParams(0, WRAP, 1f))
            f.addView(texto("-" + Fmt.money(a.monto), 13f, Ui.VERDE))
            f.setOnClickListener {
                AlertDialog.Builder(this, TEMA)
                    .setTitle("¿Borrar este abono de ${Fmt.money(a.monto)}?")
                    .setMessage("También se quita el ingreso que se registró en tu cuenta.")
                    .setPositiveButton("Borrar") { _, _ -> Deudas.borrarAbono(this, d.id, a.id); render() }
                    .setNegativeButton("Cancelar", null).show()
            }
            card.addView(f)
        }

        val bots = LinearLayout(this)
        bots.orientation = LinearLayout.HORIZONTAL
        val lpB = LinearLayout.LayoutParams(MATCH, WRAP); lpB.topMargin = dp(8)
        bots.layoutParams = lpB
        if (p > 0.005) {
            val ab = boton("Abonar", 0xFF2E7D32.toInt())
            ab.setOnClickListener { abonar(d) }
            bots.addView(ab, LinearLayout.LayoutParams(0, dp(40), 1f))
        }
        val mas = boton("+ Cargo", Ui.PISTA)
        mas.setOnClickListener { nuevaDeuda(d.nombre) }
        val lpM = LinearLayout.LayoutParams(0, dp(40), 1f); lpM.marginStart = dp(6); lpM.marginEnd = dp(6)
        bots.addView(mas, lpM)
        val comp = boton("Compartir", 0xFF1E88E5.toInt())
        comp.setOnClickListener { compartir(d) }
        bots.addView(comp, LinearLayout.LayoutParams(0, dp(40), 1f))
        card.addView(bots)
        return card
    }

    // ---------- acciones ----------
    private fun cambiarArchivo(d: Deudor, archivar: Boolean) {
        if (archivar && d.pendiente > 0.005) {
            AlertDialog.Builder(this, TEMA)
                .setTitle("${d.nombre} aún debe ${Fmt.money(d.pendiente)}")
                .setMessage("¿Archivar de todos modos?")
                .setPositiveButton("Archivar") { _, _ -> Deudas.archivar(this, d.id, true); render() }
                .setNegativeButton("Cancelar") { _, _ -> render() }
                .setOnCancelListener { render() }
                .show()
        } else {
            Deudas.archivar(this, d.id, archivar)
            render()
        }
    }

    private fun nuevaDeuda(nombrePre: String?) {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val c = contenedor(ctx)
        val nombre = AutoCompleteTextView(ctx)
        nombre.hint = "¿Quién te debe?"
        nombre.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        nombre.threshold = 1
        nombre.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_dropdown_item_1line, Deudas.nombres(this)))
        if (nombrePre != null) nombre.setText(nombrePre)
        c.addView(nombre)
        val concepto = EditText(ctx)
        concepto.hint = "Concepto (ej. Audífonos, préstamo)"
        concepto.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        c.addView(concepto)
        val monto = campoMonto(ctx, "Monto ($)", null)
        c.addView(monto)
        val cal = Calendar.getInstance()
        c.addView(botonFecha(ctx, cal))
        val nota = TextView(ctx)
        nota.text = "Esto no se registra como gasto: solo anota lo que te deben."
        nota.textSize = 12f
        nota.setPadding(0, dp(6), 0, 0)
        c.addView(nota)

        val dlg = b.setTitle(if (nombrePre != null) "Nuevo cargo a $nombrePre" else "Nueva deuda").setView(c)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = nombre.text.toString().trim()
                val m = leer(monto)
                when {
                    n.isEmpty() -> nombre.error = "Escribe el nombre"
                    m == null || m <= 0.0 -> monto.error = "Monto inválido"
                    else -> {
                        Deudas.agregarCargo(this, n, concepto.text.toString().trim(), m, cal.timeInMillis, 0)
                        dlg.dismiss()
                        render()
                    }
                }
            }
        }
        dlg.show()
    }

    private fun editarCargo(d: Deudor, c: Cargo) {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val cont = contenedor(ctx)
        val concepto = EditText(ctx)
        concepto.hint = "Concepto"
        concepto.setText(c.concepto)
        cont.addView(concepto)
        val monto = campoMonto(ctx, "Monto ($)", c.monto)
        cont.addView(monto)
        if (c.movId != 0L) {
            val t = TextView(ctx)
            t.text = "Viene de una cuenta dividida. Si cambias el monto, también se ajusta lo que pagaste por los demás."
            t.textSize = 12f
            t.setPadding(0, dp(6), 0, 0)
            cont.addView(t)
            val comp = Button(ctx)
            comp.text = "Compartir la cuenta completa"
            comp.isAllCaps = false
            comp.setOnClickListener { Division.compartir(this, c.movId) }
            cont.addView(comp)
        }
        val dlg = b.setTitle("Cargo de ${d.nombre}").setView(cont)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null)
            .setNeutralButton("Borrar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val m = leer(monto)
                if (m == null || m <= 0.0) monto.error = "Monto inválido"
                else {
                    Deudas.editarCargo(this, d.id, c.copy(concepto = concepto.text.toString().trim(), monto = m))
                    dlg.dismiss(); render()
                }
            }
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                Deudas.borrarCargo(this, d.id, c.id)
                dlg.dismiss(); render()
            }
        }
        dlg.show()
    }

    private fun abonar(d: Deudor) {
        val b = AlertDialog.Builder(this, TEMA)
        val ctx = b.context
        val cont = contenedor(ctx)
        val monto = campoMonto(ctx, "¿Cuánto te abonó?", d.pendiente)
        cont.addView(monto)
        val lbl = TextView(ctx)
        lbl.text = "¿A dónde entra el dinero?"
        lbl.textSize = 12f
        lbl.setPadding(0, dp(10), 0, 0)
        cont.addView(lbl)
        val cuentas = Fuentes.cuentas(this)
        val sp = Spinner(ctx)
        sp.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, cuentas.map { it.etiqueta() })
        val iEf = cuentas.indexOfFirst { it.id == Fuentes.EFECTIVO }
        if (iEf >= 0) sp.setSelection(iEf)
        cont.addView(sp)
        val cal = Calendar.getInstance()
        cont.addView(botonFecha(ctx, cal))
        val nota = TextView(ctx)
        nota.text = "Se registra como ingreso en esa cuenta."
        nota.textSize = 12f
        cont.addView(nota)

        val dlg = b.setTitle("Abono de ${d.nombre}").setView(cont)
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null).create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val m = leer(monto)
                val cuenta = cuentas.getOrNull(sp.selectedItemPosition)
                when {
                    m == null || m <= 0.0 -> monto.error = "Monto inválido"
                    cuenta == null -> monto.error = "No tienes cuentas"
                    else -> {
                        Deudas.abonar(this, d.id, m, cal.timeInMillis, cuenta.id)
                        dlg.dismiss()
                        val act = Deudas.buscar(this, d.id)
                        if (act != null && act.pendiente <= 0.005) {
                            AlertDialog.Builder(this, TEMA)
                                .setTitle("¡${d.nombre} ya pagó todo! 🎉")
                                .setMessage("¿Marcarlo como pagado y mandarlo al final de la lista?")
                                .setPositiveButton("Sí, archivar") { _, _ -> Deudas.archivar(this, d.id, true); render() }
                                .setNegativeButton("Ahora no") { _, _ -> render() }
                                .show()
                        }
                        render()
                    }
                }
            }
        }
        dlg.show()
    }

    private fun opcionesPersona(d: Deudor) {
        AlertDialog.Builder(this, TEMA)
            .setTitle(d.nombre)
            .setItems(arrayOf("Cambiar nombre", "Borrar persona y su historial")) { _, i ->
                if (i == 0) {
                    val b = AlertDialog.Builder(this, TEMA)
                    val e = EditText(b.context)
                    e.setText(d.nombre)
                    val c = contenedor(b.context); c.addView(e)
                    b.setTitle("Cambiar nombre").setView(c)
                        .setPositiveButton("Guardar") { _, _ ->
                            if (e.text.isNotBlank()) Deudas.renombrar(this, d.id, e.text.toString())
                            render()
                        }.setNegativeButton("Cancelar", null).show()
                } else {
                    AlertDialog.Builder(this, TEMA)
                        .setTitle("¿Borrar a ${d.nombre}?")
                        .setMessage("Se borran sus cargos. Los abonos que ya registraste como ingreso se quedan en tus movimientos.")
                        .setPositiveButton("Borrar") { _, _ -> Deudas.borrarDeudor(this, d.id); render() }
                        .setNegativeButton("Cancelar", null).show()
                }
            }.show()
    }

    private fun compartir(d: Deudor) {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "text/plain"
        i.putExtra(Intent.EXTRA_TEXT, Deudas.mensaje(d))
        startActivity(Intent.createChooser(i, "Enviar detalle a ${d.nombre}"))
    }
}
