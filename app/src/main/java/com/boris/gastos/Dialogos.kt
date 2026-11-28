package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.text.InputType
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object Dialogos {

    fun agregar(act: Activity, tipo: String, mesSel: Int, alTerminar: (Boolean) -> Unit) {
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
        cont.addView(monto)

        var spinner: Spinner? = null
        if (esGasto) {
            val sp = Spinner(ctx)
            sp.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, Categorias.lista)
            cont.addView(sp)
            spinner = sp
        }

        val nota = EditText(ctx)
        nota.hint = if (esGasto) "Nota (opcional)" else "Descripción (ej. Quincena)"
        nota.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        cont.addView(nota)

        val cal = Calendar.getInstance()
        if (mesSel != Store.monthKey(cal.timeInMillis)) {
            cal.set(mesSel / 12, mesSel % 12, 1, 12, 0, 0)
        }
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
        val dlg = builder
            .setTitle(if (esGasto) "Nuevo gasto" else "Agregar ingreso")
            .setView(cont)
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Cancelar", null)
            .create()

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val txt = monto.text.toString().trim()
                val v = txt.toDoubleOrNull() ?: txt.replace(",", ".").toDoubleOrNull()
                if (v == null || v <= 0.0) {
                    monto.error = "Monto inválido"
                } else {
                    Store.add(
                        act,
                        Movimiento(
                            System.currentTimeMillis(), tipo, v,
                            spinner?.selectedItem?.toString() ?: "",
                            nota.text.toString().trim(), cal.timeInMillis
                        )
                    )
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
