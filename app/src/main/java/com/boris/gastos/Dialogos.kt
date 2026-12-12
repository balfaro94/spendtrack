package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object Dialogos {

    /** Si con este gasto la categoría pasa (o se acerca) a su meta del mes, avisa. */
    fun avisarMeta(act: Activity, m: Movimiento) {
        val c = Categorias.buscar(act, m.categoria) ?: return
        if (c.meta <= 0) return
        val gastado = Store.delMes(Store.all(act), Store.monthKey(m.fecha))
            .filter { it.tipo == "gasto" && it.categoria == c.nombre }.sumOf { it.monto }
        val msg = when {
            gastado > c.meta -> "⚠️ Te pasaste de tu meta en ${c.nombre}: ${Fmt.money(gastado)} de ${Fmt.money(c.meta)}"
            gastado >= c.meta * 0.8 -> "Vas en ${Fmt.money(gastado)} de ${Fmt.money(c.meta)} en ${c.nombre}"
            else -> return
        }
        android.widget.Toast.makeText(act, msg, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun etiqueta(ctx: Context, s: String): TextView {
        val t = TextView(ctx)
        t.text = s
        t.textSize = 13f
        t.setTypeface(t.typeface, android.graphics.Typeface.BOLD)
        t.setPadding(0, Ui.dp(ctx, 12), 0, 0)
        return t
    }

    private fun spinner(ctx: Context, items: List<String>, sel: Int): Spinner {
        val sp = Selector.crear(ctx, items)
        if (sel >= 0 && sel < items.size) sp.setSelection(sel)
        return sp
    }

    /** tipo: "gasto", "ingreso" o "pago". [tarjetaPago] preselecciona la tarjeta en un pago nuevo. */
    fun agregar(
        act: Activity, tipo: String, mesSel: Int, existente: Movimiento? = null,
        tarjetaPago: String? = null, fuentePre: String? = null, alTerminar: (Boolean) -> Unit
    ) {
        val builder = AlertDialog.Builder(act, Ui.temaDialogo)
        val ctx = builder.context
        val esGasto = tipo == "gasto"
        val esPago = tipo == "pago"
        val movs = Store.all(act)

        val cont = LinearLayout(ctx)
        cont.orientation = LinearLayout.VERTICAL
        val p = Ui.dp(act, 20)
        cont.setPadding(p, Ui.dp(act, 8), p, 0)

        val monto = EditText(ctx)
        monto.hint = "Monto ($)"
        monto.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        if (existente != null) monto.setText(String.format(Locale.US, "%.2f", existente.monto))
        cont.addView(monto)
        Calculadora.preparar(ctx, monto, cont)

        // --- Categoría (solo gastos) ---
        val cats = Categorias.lista(act)
        var spCat: Spinner? = null
        if (esGasto) {
            cont.addView(etiqueta(ctx, "Categoría (toca para elegir)"))
            val idx = if (existente != null) cats.indexOfFirst { it.nombre == existente.categoria } else 0
            val sp = spinner(ctx, cats.map { it.nombre }, idx)
            cont.addView(sp)
            spCat = sp
        }

        // --- Fuente ---
        // gasto: cualquier fuente · ingreso: solo cuentas · pago: tarjeta destino + cuenta origen
        val todas = Fuentes.lista(act)
        val cuentas = todas.filter { !it.esCredito }
        val tarjetas = todas.filter { it.esCredito }
        fun conDisp(f: Fuente) = "${f.etiqueta()}  (disp. ${Fmt.money(Fuentes.disponible(f, movs))})"

        var spFuente: Spinner? = null
        var spDestino: Spinner? = null
        var opcionesFuente: List<String> = emptyList()   // ids en el mismo orden que el spinner
        when {
            esGasto -> {
                cont.addView(etiqueta(ctx, "¿Con qué pagaste? (toca para elegir)"))
                opcionesFuente = todas.map { it.id }
                val sel = opcionesFuente.indexOf(existente?.fuente ?: fuentePre ?: Fuentes.EFECTIVO)
                val sp = spinner(ctx, todas.map { conDisp(it) }, if (sel >= 0) sel else 0)
                cont.addView(sp)
                spFuente = sp
            }
            esPago -> {
                // Transferencia entre tus cuentas y tarjetas (incluye pagar una tarjeta). No es gasto ni ingreso.
                cont.addView(etiqueta(ctx, "¿De dónde sale?"))
                opcionesFuente = todas.map { it.id } + ""
                val sel = opcionesFuente.indexOf(existente?.fuente ?: fuentePre ?: Fuentes.EFECTIVO)
                val sp = spinner(ctx, todas.map { conDisp(it) } + "Otra cuenta fuera de la app (no descontar)", if (sel >= 0) sel else 0)
                cont.addView(sp)
                spFuente = sp
                cont.addView(etiqueta(ctx, "¿A dónde va?"))
                val preD = existente?.destino ?: tarjetaPago ?: (tarjetas.firstOrNull()?.id ?: todas.getOrNull(1)?.id ?: "")
                val selT = todas.indexOfFirst { it.id == preD }
                val spD = spinner(ctx, todas.map { conDisp(it) }, if (selT >= 0) selT else 0)
                cont.addView(spD)
                spDestino = spD
                val n = TextView(ctx)
                n.text = "Es una transferencia entre tus cuentas: baja el disponible de una y sube el de la otra. No cuenta como gasto ni como ingreso."
                n.textSize = 12f
                n.setPadding(0, Ui.dp(ctx, 6), 0, 0)
                cont.addView(n)
            }
            else -> {
                cont.addView(etiqueta(ctx, "¿A dónde entra?"))
                opcionesFuente = cuentas.map { it.id }
                val sel = opcionesFuente.indexOf(existente?.fuente ?: fuentePre ?: Fuentes.EFECTIVO)
                val sp = spinner(ctx, cuentas.map { conDisp(it) }, if (sel >= 0) sel else 0)
                cont.addView(sp)
                spFuente = sp
            }
        }

        val nota = EditText(ctx)
        nota.hint = if (esGasto || esPago) "Nota (opcional)" else "Descripción (ej. Quincena)"
        nota.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        if (existente != null) nota.setText(existente.nota)
        cont.addView(nota)
        spCat?.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                nota.hint = if (cats[pos].notaObligatoria) "Nota (obligatoria)" else "Nota (opcional)"
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val cal = Calendar.getInstance()
        if (mesSel != Store.monthKey(cal.timeInMillis)) {
            cal.set(mesSel / 12, mesSel % 12, 1, 12, 0, 0)
        }
        if (existente != null) cal.timeInMillis = existente.fecha
        val fechaBtn = Button(ctx)
        val df = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        fechaBtn.text = "Fecha: " + df.format(cal.time)
        fechaBtn.setOnClickListener {
            DatePickerDialog(act, { _, y, m, d ->
                cal.set(Calendar.YEAR, y); cal.set(Calendar.MONTH, m); cal.set(Calendar.DAY_OF_MONTH, d)
                fechaBtn.text = "Fecha: " + df.format(cal.time)
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        cont.addView(fechaBtn)

        // Dividir cuenta (solo al crear un gasto)
        var chkDividir: CheckBox? = null
        if (esGasto && existente == null) {
            val chk = CheckBox(ctx)
            chk.text = "Dividir cuenta con otros"
            cont.addView(chk)
            chkDividir = chk
        }
        val dividirChk = chkDividir
        var paraDividir: Movimiento? = null

        // Editar un gasto o ingreso que en realidad fue dinero movido entre tus cuentas
        var convertir: Movimiento? = null
        var dlgRef: AlertDialog? = null
        if (existente != null && (esGasto || tipo == "ingreso")) {
            val conv = TextView(ctx)
            conv.text = "⇄ No era ${if (esGasto) "gasto" else "ingreso"}: convertir en transferencia"
            conv.textSize = 14f
            conv.setTextColor(0xFF64B5F6.toInt())
            conv.setPadding(0, Ui.dp(ctx, 12), 0, Ui.dp(ctx, 4))
            conv.setOnClickListener {
                convertir = if (esGasto) existente.copy(tipo = "pago", destino = "", categoria = "")
                else existente.copy(tipo = "pago", destino = existente.fuente, fuente = "", categoria = "")
                dlgRef?.dismiss()
            }
            cont.addView(conv)
        }

        var guardado = false
        builder
            .setTitle(
                when {
                    esPago -> if (existente != null) "Editar transferencia" else "Transferir / pagar tarjeta"
                    existente != null -> if (esGasto) "Editar gasto" else "Editar ingreso"
                    esGasto -> "Nuevo gasto"
                    else -> "Agregar ingreso"
                }
            )
            .setView(cont)
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Cancelar", null)
        if (existente != null) {
            builder.setNeutralButton("Borrar") { _, _ ->
                Store.delete(act, existente.id)
                guardado = true
            }
        }
        val dlg = builder.create()
        dlgRef = dlg

        val fuenteSpinner = spFuente
        val destinoSpinner = spDestino
        val opciones = opcionesFuente
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val txt = monto.text.toString().trim()
                val v = Calculadora.evaluar(txt)
                val cat = spCat?.selectedItem?.toString() ?: ""
                val fuenteId = if (fuenteSpinner != null) opciones.getOrNull(fuenteSpinner.selectedItemPosition) ?: Fuentes.EFECTIVO else Fuentes.EFECTIVO
                val destinoId = if (esPago && destinoSpinner != null) todas.getOrNull(destinoSpinner.selectedItemPosition)?.id ?: "" else ""
                if (esPago && destinoId == fuenteId) {
                    android.widget.Toast.makeText(act, "El origen y el destino son la misma cuenta", android.widget.Toast.LENGTH_LONG).show()
                } else if (v == null || v <= 0.0) {
                    monto.error = if (Calculadora.esOperacion(txt)) "Revisa la operación" else "Monto inválido"
                } else if (esGasto && cats.firstOrNull { it.nombre == cat }?.notaObligatoria == true && nota.text.toString().isBlank()) {
                    nota.error = "Escribe en qué fue el gasto"
                    nota.requestFocus()
                } else {
                    val m = Movimiento(
                        existente?.id ?: System.currentTimeMillis(), tipo, v, cat,
                        nota.text.toString().trim(), cal.timeInMillis, fuenteId, destinoId
                    )
                    if (dividirChk != null && dividirChk.isChecked) {
                        paraDividir = m
                    } else {
                        val dup = if (existente == null) Store.posibleDuplicado(act, m) else null
                        if (dup != null) {
                            // Parece repetido: confirma antes de guardar
                            AlertDialog.Builder(act, Ui.temaDialogo)
                                .setTitle("¿Lo registraste dos veces? 🤔")
                                .setMessage("Hoy ya tienes uno igual:\n\n${Store.descripcionCorta(act, dup)}\n\n¿Guardarlo de todos modos?")
                                .setPositiveButton("Sí, guardar") { _, _ ->
                                    Store.add(act, m)
                                    guardado = true
                                    if (esGasto) avisarMeta(act, m)
                                    dlg.dismiss()
                                }
                                .setNegativeButton("No, es repetido") { _, _ -> dlg.dismiss() }
                                .show()
                            return@setOnClickListener
                        }
                        if (existente != null) Store.update(act, m) else Store.add(act, m)
                        guardado = true
                        if (esGasto) avisarMeta(act, m)
                    }
                    dlg.dismiss()
                }
            }
            monto.requestFocus()
        }
        dlg.setOnDismissListener {
            val c = convertir
            if (c != null) { agregar(act, "pago", mesSel, c, alTerminar = alTerminar); return@setOnDismissListener }
            val m = paraDividir
            if (m != null) Division.iniciar(act, m, alTerminar) else alTerminar(guardado)
        }
        dlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dlg.show()
    }
}
