package com.boris.gastos

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** Pantalla para crear y editar cuentas (efectivo/débito) y tarjetas de crédito. */
class FuentesActivity : Activity() {

    private lateinit var root: LinearLayout
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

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

    private fun circulo(color: Int, borde: Boolean): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(color)
        if (borde) g.setStroke(dp(3), Ui.TXT)
        return g
    }

    private fun botonChico(s: String): TextView {
        val t = texto(s, 18f, Ui.SUB, true)
        t.gravity = Gravity.CENTER
        t.setPadding(dp(10), dp(4), dp(10), dp(4))
        return t
    }

    private fun seccion(titulo: String, lista: List<Fuente>, todas: List<Fuente>, movs: List<Movimiento>) {
        val t = texto(titulo, 13f, Ui.SUB, true)
        t.setPadding(dp(4), dp(18), 0, dp(6))
        root.addView(t)
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(Ui.CARD)
        bg.cornerRadius = dp(16).toFloat()
        card.background = bg
        card.setPadding(dp(12), dp(6), dp(6), dp(6))
        if (lista.isEmpty()) {
            val v = texto("Todavía no tienes ninguna", 13f, Ui.SUB)
            v.setPadding(0, dp(10), 0, dp(10))
            card.addView(v)
        }
        for (f in lista) {
            val fila = LinearLayout(this)
            fila.orientation = LinearLayout.HORIZONTAL
            fila.gravity = Gravity.CENTER_VERTICAL
            fila.setPadding(0, dp(8), 0, dp(8))
            val punto = View(this)
            punto.background = circulo(f.color, false)
            val lpP = LinearLayout.LayoutParams(dp(16), dp(16)); lpP.marginEnd = dp(12)
            fila.addView(punto, lpP)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(texto(f.etiqueta(), 15f, Ui.TXT, true))
            val disp = Fuentes.disponible(f, movs)
            val det = if (f.esCredito) "Tope ${Fmt.money(f.limite)} · disponible ${Fmt.money(disp)}"
            else "Disponible ${Fmt.money(disp)}"
            col.addView(texto(det, 12f, Ui.SUB))
            fila.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            val i = todas.indexOf(f)
            val arriba = botonChico("↑")
            arriba.alpha = if (i == 0) 0.25f else 1f
            arriba.setOnClickListener { Fuentes.mover(this, f.id, -1); render() }
            val abajo = botonChico("↓")
            abajo.alpha = if (i == todas.size - 1) 0.25f else 1f
            abajo.setOnClickListener { Fuentes.mover(this, f.id, 1); render() }
            fila.addView(arriba)
            fila.addView(abajo)
            fila.setOnClickListener { editar(f, f.tipo) }
            card.addView(fila)
        }
        root.addView(card, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun render() {
        root.removeAllViews()
        val cab = LinearLayout(this)
        cab.orientation = LinearLayout.HORIZONTAL
        cab.gravity = Gravity.CENTER_VERTICAL
        val atras = botonChico("‹")
        atras.textSize = 26f
        atras.setTextColor(Ui.TXT)
        atras.setOnClickListener { finish() }
        cab.addView(atras)
        cab.addView(texto("Fuentes y tarjetas", 22f, Ui.TXT, true))
        root.addView(cab)
        root.addView(texto("Define de dónde sale tu dinero. En las tarjetas, el tope es lo máximo que TÚ quieres gastar (no tiene que ser el límite del banco).", 12f, Ui.SUB))

        val todas = Fuentes.lista(this)
        val movs = Store.all(this)
        seccion("EFECTIVO Y CUENTAS", todas.filter { !it.esCredito }, todas, movs)
        seccion("TARJETAS DE CRÉDITO", todas.filter { it.esCredito }, todas, movs)

        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        val lpF = LinearLayout.LayoutParams(MATCH, WRAP); lpF.topMargin = dp(16)
        fila.layoutParams = lpF
        val bT = boton("+ Tarjeta de crédito", Ui.ACENTO)
        bT.setOnClickListener { editar(null, Fuentes.CREDITO) }
        val bC = boton("+ Cuenta", Ui.PISTA)
        bC.setOnClickListener { editar(null, Fuentes.CUENTA) }
        val lp1 = LinearLayout.LayoutParams(0, dp(50), 1.3f); lp1.marginEnd = dp(6)
        val lp2 = LinearLayout.LayoutParams(0, dp(50), 1f); lp2.marginStart = dp(6)
        fila.addView(bT, lp1)
        fila.addView(bC, lp2)
        root.addView(fila)
    }

    private fun boton(s: String, color: Int): Button {
        val b = Button(this)
        b.text = s
        b.isAllCaps = false
        b.textSize = 14f
        b.setTextColor(Ui.TXT)
        val g = GradientDrawable()
        g.setColor(color)
        g.cornerRadius = dp(12).toFloat()
        b.background = g
        return b
    }

    private fun editar(original: Fuente?, tipoInicial: String) {
        val builder = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        val ctx = builder.context
        val todas = Fuentes.lista(this)

        val cont = LinearLayout(ctx)
        cont.orientation = LinearLayout.VERTICAL
        cont.setPadding(dp(20), dp(8), dp(20), 0)

        // Tipo (solo al crear)
        var tipo = tipoInicial
        val grupo = RadioGroup(ctx)
        grupo.orientation = RadioGroup.HORIZONTAL
        val rCred = RadioButton(ctx); rCred.text = "Tarjeta de crédito"; rCred.id = View.generateViewId()
        val rCta = RadioButton(ctx); rCta.text = "Cuenta / efectivo"; rCta.id = View.generateViewId()
        grupo.addView(rCred); grupo.addView(rCta)
        grupo.check(if (tipo == Fuentes.CREDITO) rCred.id else rCta.id)
        if (original == null) cont.addView(grupo)

        val nombre = EditText(ctx)
        nombre.hint = "Nombre (ej. Visa Oro, Cuenta nómina)"
        nombre.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        nombre.setText(original?.nombre ?: "")
        cont.addView(nombre)

        val banco = EditText(ctx)
        banco.hint = "Banco (opcional)"
        banco.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        banco.setText(original?.banco ?: "")
        cont.addView(banco)

        val apodos = EditText(ctx)
        apodos.hint = "Apodos para la voz (ej. negra, la black)"
        apodos.inputType = InputType.TYPE_CLASS_TEXT
        apodos.setText(original?.apodos ?: "")
        cont.addView(apodos)

        val lblLim = TextView(ctx)
        lblLim.text = "Disponible máximo que quieres usar (tu tope)"
        lblLim.setPadding(0, dp(10), 0, 0)
        val limite = EditText(ctx)
        limite.hint = "Ej. 500"
        limite.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        if (original != null && original.esCredito) limite.setText(String.format(Locale.US, "%.2f", original.limite))
        cont.addView(lblLim)
        cont.addView(limite)
        fun mostrarLimite() {
            val v = if (tipo == Fuentes.CREDITO) View.VISIBLE else View.GONE
            lblLim.visibility = v; limite.visibility = v
        }
        mostrarLimite()
        grupo.setOnCheckedChangeListener { _, id ->
            tipo = if (id == rCred.id) Fuentes.CREDITO else Fuentes.CUENTA
            mostrarLimite()
        }

        val lblColor = TextView(ctx)
        lblColor.text = "Color"
        lblColor.setPadding(0, dp(12), 0, dp(6))
        cont.addView(lblColor)
        val usados = todas.filter { it.id != original?.id }.map { it.color }
        var colorSel = original?.color ?: (Categorias.PALETA.firstOrNull { it !in usados } ?: Categorias.PALETA[0])
        val filaColores = LinearLayout(ctx)
        filaColores.orientation = LinearLayout.HORIZONTAL
        val vistas = mutableListOf<View>()
        for (col in Categorias.PALETA) {
            val v = View(ctx)
            v.background = circulo(col, col == colorSel)
            val lp = LinearLayout.LayoutParams(dp(34), dp(34)); lp.marginEnd = dp(8)
            v.setOnClickListener {
                colorSel = col
                vistas.forEachIndexed { k, w -> w.background = circulo(Categorias.PALETA[k], Categorias.PALETA[k] == colorSel) }
            }
            vistas.add(v)
            filaColores.addView(v, lp)
        }
        val hs = HorizontalScrollView(ctx)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(filaColores)
        cont.addView(hs)

        val titulo = when {
            original == null -> "Nueva fuente"
            original.esCredito -> "Editar tarjeta"
            else -> "Editar cuenta"
        }
        builder.setTitle(titulo).setView(cont)
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Cancelar", null)
        if (original != null) builder.setNeutralButton("Borrar", null)
        val dlg = builder.create()

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = nombre.text.toString().trim()
                val b = banco.text.toString().trim()
                val lt = limite.text.toString().trim()
                val lim = lt.toDoubleOrNull() ?: lt.replace(",", ".").toDoubleOrNull()
                when {
                    n.isEmpty() -> nombre.error = "Escribe un nombre"
                    tipo == Fuentes.CREDITO && (lim == null || lim <= 0.0) -> limite.error = "Escribe tu tope"
                    else -> {
                        Fuentes.guardarUna(
                            this,
                            Fuente(
                                original?.id ?: "f${System.currentTimeMillis()}", n, b, tipo, colorSel,
                                if (tipo == Fuentes.CREDITO) lim ?: 0.0 else 0.0,
                                apodos.text.toString().trim()
                            )
                        )
                        dlg.dismiss()
                        render()
                    }
                }
            }
            if (original != null) {
                dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                    dlg.dismiss()
                    borrar(original)
                }
            }
        }
        dlg.show()
    }

    private fun borrar(f: Fuente) {
        val tema = android.R.style.Theme_DeviceDefault_Dialog_Alert
        val otras = Fuentes.lista(this).filter { it.id != f.id }
        if (!f.esCredito && otras.none { !it.esCredito }) {
            AlertDialog.Builder(this, tema)
                .setMessage("Necesitas al menos una cuenta para registrar tus ingresos.")
                .setPositiveButton("OK", null).show()
            return
        }
        val n = Fuentes.contarMovimientos(this, f.id)
        if (n == 0) {
            AlertDialog.Builder(this, tema)
                .setTitle("¿Borrar \"${f.etiqueta()}\"?")
                .setPositiveButton("Borrar") { _, _ -> Fuentes.borrar(this, f.id, null); render() }
                .setNegativeButton("Cancelar", null).show()
            return
        }
        // Una cuenta solo puede pasar sus movimientos a otra cuenta (los ingresos necesitan una cuenta)
        val destinos = if (f.esCredito) otras else otras.filter { !it.esCredito }
        val nombres = destinos.map { it.etiqueta() }.toTypedArray()
        AlertDialog.Builder(this, tema)
            .setTitle("\"${f.etiqueta()}\" tiene ${if (n == 1) "1 movimiento" else "$n movimientos"}. ¿A dónde los paso?")
            .setItems(nombres) { _, which ->
                Fuentes.borrar(this, f.id, destinos[which])
                render()
            }
            .setNegativeButton("Cancelar", null).show()
    }
}
