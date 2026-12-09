package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object Dialogos {

    fun agregar(act: Activity, tipo: String, mesSel: Int, existente: Movimiento? = null, alTerminar: (Boolean) -> Unit) {
        val builder = AlertDialog.Builder(act, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        val ctx = builder.context
        val esGasto = tipo == "gasto"

        val cont = LinearLayout(ctx)
        cont.orientation = LinearLayout.VERTICAL
        val p = Ui.dp(act, 20)
        cont.setPadding(p, Ui.dp(act, 8), p, 0)

        val monto = EditText(ctx)
        monto.hint = "Monto ($)"
        monto.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        if (existente != null) monto.setText(String.format(Locale.US, "%.2f", existente.monto))
        cont.addView(monto)

        val cats = Categorias.lista(act)
        var spinner: Spinner? = null
        if (esGasto) {
            val sp = Spinner(ctx)
            sp.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, cats.map { it.nombre })
            if (existente != null) {
                val idx = cats.indexOfFirst { it.nombre == existente.categoria }
                if (idx >= 0) sp.setSelection(idx)
            }
            cont.addView(sp)
            spinner = sp
        }

        val nota = EditText(ctx)
        nota.hint = if (esGasto) "Nota (opcional)" else "Descripción (ej. Quincena)"
        nota.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        if (existente != null) nota.setText(existente.nota)
        cont.addView(nota)
        spinner?.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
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

        var guardado = false
        builder
            .setTitle(
                when {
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

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val txt = monto.text.toString().trim()
                val v = txt.toDoubleOrNull() ?: txt.replace(",", ".").toDoubleOrNull()
                val cat = spinner?.selectedItem?.toString() ?: ""
                if (v == null || v <= 0.0) {
                    monto.error = "Monto inválido"
                } else if (cats.firstOrNull { it.nombre == cat }?.notaObligatoria == true && nota.text.toString().isBlank()) {
                    nota.error = "Escribe en qué fue el gasto"
                    nota.requestFocus()
                } else {
                    val m = Movimiento(
                        existente?.id ?: System.currentTimeMillis(), tipo, v,
                        spinner?.selectedItem?.toString() ?: "",
                        nota.text.toString().trim(), cal.timeInMillis
                    )
                    if (existente != null) Store.update(act, m) else Store.add(act, m)
                    guardado = true
                    dlg.dismiss()
                }
            }
            monto.requestFocus()
        }
        dlg.setOnDismissListener { alTerminar(guardado) }
        dlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dlg.show()
    }
}
