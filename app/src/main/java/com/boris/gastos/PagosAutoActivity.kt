package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.util.Locale

/** Pagos automáticos: suscripciones, cuotas, servicios que se cobran cada mes. */
class PagosAutoActivity : Activity() {

    private lateinit var root: LinearLayout
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val TEMA = android.R.style.Theme_DeviceDefault_Dialog_Alert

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
        PagosAuto.crearCanal(this)
        PagosAuto.programar(this)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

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

    private fun pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 10)
        }
    }

    private fun render() {
        root.removeAllViews()
        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val atras = texto("‹", 26f, Ui.TXT, true)
        atras.setPadding(dp(4), 0, dp(14), 0)
        atras.setOnClickListener { finish() }
        cab.addView(atras)
        cab.addView(texto("Pagos automáticos", 22f, Ui.TXT, true))
        root.addView(cab)
        root.addView(texto("Suscripciones, cuotas o servicios que se cobran cada mes. El día que toca te llega una notificación: toca \"Ya se pagó\" y se registra el gasto en su fuente.", 12f, Ui.SUB))

        val nuevo = boton("+ Nuevo pago automático", Ui.ACENTO)
        nuevo.textSize = 15f
        nuevo.setOnClickListener { editar(null) }
        val lpN = LinearLayout.LayoutParams(MATCH, dp(48)); lpN.topMargin = dp(12)
        root.addView(nuevo, lpN)

        val pagos = PagosAuto.lista(this)
        if (pagos.isEmpty()) {
            val v = texto("Todavía no tienes pagos automáticos.", 14f, Ui.SUB)
            v.setPadding(0, dp(16), 0, 0)
            root.addView(v)
            return
        }
        val totalMes = pagos.sumOf { it.monto }
        val tot = texto("Total al mes: ${Fmt.money(totalMes)}", 13f, Ui.SUB, true)
        tot.setPadding(dp(4), dp(14), 0, 0)
        root.addView(tot)

        for (p in pagos) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            val g = GradientDrawable()
            g.setColor(Ui.CARD)
            g.cornerRadius = dp(16).toFloat()
            card.background = g
            card.setPadding(dp(14), dp(12), dp(14), dp(12))
            val lp = LinearLayout.LayoutParams(MATCH, WRAP); lp.topMargin = dp(10)

            val fila = LinearLayout(this)
            fila.orientation = LinearLayout.HORIZONTAL
            fila.gravity = Gravity.CENTER_VERTICAL
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(texto(p.nombre, 16f, Ui.TXT, true))
            col.addView(texto("Día ${p.dia} · ${Fuentes.nombre(this, p.fuente)} · ${p.categoria}", 12f, Ui.SUB))
            fila.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            fila.addView(texto(Fmt.money(p.monto), 16f, Ui.TXT, true))
            fila.setOnClickListener { editar(p) }
            card.addView(fila)

            val estado = LinearLayout(this)
            estado.orientation = LinearLayout.HORIZONTAL
            estado.gravity = Gravity.CENTER_VERTICAL
            estado.setPadding(0, dp(8), 0, 0)
            val pagado = PagosAuto.pagadoEsteMes(p)
            val pendiente = PagosAuto.pendienteHoy(p)
            val txt = when {
                pagado -> "✓ Pagado este mes"
                pendiente -> "⏰ Toca pagar (día ${PagosAuto.diaEsteMes(p)})"
                else -> "Próximo: día ${PagosAuto.diaEsteMes(p)}"
            }
            estado.addView(texto(txt, 13f, if (pagado) Ui.VERDE else if (pendiente) 0xFFFFA726.toInt() else Ui.SUB, true),
                LinearLayout.LayoutParams(0, WRAP, 1f))
            val b = if (pagado) boton("Deshacer", Ui.PISTA) else boton("Marcar pagado", 0xFF2E7D32.toInt())
            b.setOnClickListener {
                if (pagado) {
                    AlertDialog.Builder(this, TEMA)
                        .setTitle("¿Deshacer el pago de este mes?")
                        .setMessage("Se borra el gasto de ${Fmt.money(p.monto)} que se registró.")
                        .setPositiveButton("Deshacer") { _, _ -> PagosAuto.desmarcar(this, p.id); render() }
                        .setNegativeButton("Cancelar", null).show()
                } else {
                    PagosAuto.marcarPagado(this, p.id)
                    render()
                }
            }
            estado.addView(b, LinearLayout.LayoutParams(WRAP, dp(38)))
            card.addView(estado)
            root.addView(card, lp)
        }
    }

    private fun editar(original: PagoAuto?) {
        val builder = AlertDialog.Builder(this, TEMA)
        val ctx = builder.context
        val cont = LinearLayout(ctx)
        cont.orientation = LinearLayout.VERTICAL
        cont.setPadding(dp(20), dp(8), dp(20), 0)

        fun etiqueta(s: String) {
            val t = TextView(ctx); t.text = s; t.textSize = 12f; t.setPadding(0, dp(10), 0, 0); cont.addView(t)
        }

        val nombre = EditText(ctx)
        nombre.hint = "Nombre (ej. Netflix, Internet, Gym)"
        nombre.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        nombre.setText(original?.nombre ?: "")
        cont.addView(nombre)

        val monto = EditText(ctx)
        monto.hint = "Monto ($)"
        monto.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        if (original != null) monto.setText(String.format(Locale.US, "%.2f", original.monto))
        cont.addView(monto)

        val dia = EditText(ctx)
        dia.hint = "Día del mes que se cobra (1-31)"
        dia.inputType = InputType.TYPE_CLASS_NUMBER
        if (original != null) dia.setText(original.dia.toString())
        cont.addView(dia)

        etiqueta("¿De dónde se cobra?")
        val fuentes = Fuentes.lista(this)
        val spF = Spinner(ctx)
        spF.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, fuentes.map { it.etiqueta() })
        val iF = fuentes.indexOfFirst { it.id == (original?.fuente ?: Fuentes.EFECTIVO) }
        if (iF >= 0) spF.setSelection(iF)
        cont.addView(spF)

        etiqueta("Categoría")
        val cats = Categorias.nombres(this)
        val spC = Spinner(ctx)
        spC.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, cats)
        val iC = cats.indexOf(original?.categoria ?: "")
        if (iC >= 0) spC.setSelection(iC)
        cont.addView(spC)

        builder.setTitle(if (original == null) "Nuevo pago automático" else "Editar pago automático")
            .setView(cont)
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Cancelar", null)
        if (original != null) builder.setNeutralButton("Borrar", null)
        val dlg = builder.create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = nombre.text.toString().trim()
                val mt = monto.text.toString().trim()
                val m = mt.toDoubleOrNull() ?: mt.replace(",", ".").toDoubleOrNull()
                val d = dia.text.toString().toIntOrNull()
                val f = fuentes.getOrNull(spF.selectedItemPosition)
                when {
                    n.isEmpty() -> nombre.error = "Escribe un nombre"
                    m == null || m <= 0.0 -> monto.error = "Monto inválido"
                    d == null || d < 1 || d > 31 -> dia.error = "Del 1 al 31"
                    f == null -> nombre.error = "Agrega una fuente primero"
                    else -> {
                        PagosAuto.guardarUno(
                            this,
                            PagoAuto(
                                original?.id ?: System.currentTimeMillis(), n, m,
                                cats.getOrNull(spC.selectedItemPosition) ?: "", f.id, d,
                                original?.ultimoMes ?: -1, original?.ultimoMov ?: 0
                            )
                        )
                        pedirPermisoNotificaciones()
                        PagosAuto.notificarPendientes(this)
                        dlg.dismiss()
                        render()
                    }
                }
            }
            if (original != null) {
                dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    AlertDialog.Builder(this, TEMA)
                        .setTitle("¿Borrar \"${original.nombre}\"?")
                        .setMessage("Los gastos que ya se registraron se quedan en tus movimientos.")
                        .setPositiveButton("Borrar") { _, _ -> PagosAuto.borrar(this, original.id); dlg.dismiss(); render() }
                        .setNegativeButton("Cancelar", null).show()
                }
            }
        }
        dlg.show()
    }
}
