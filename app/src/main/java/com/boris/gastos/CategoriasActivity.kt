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
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Pantalla para crear, editar, ordenar y borrar categorías. */
class CategoriasActivity : Activity() {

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
        cab.addView(texto("Categorías", 22f, Ui.TXT, true))
        root.addView(cab)
        root.addView(texto("Toca una para editarla. Usa las flechas para ordenarlas.", 12f, Ui.SUB))

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        val bg = GradientDrawable()
        bg.setColor(Ui.CARD)
        bg.cornerRadius = dp(16).toFloat()
        card.background = bg
        card.setPadding(dp(12), dp(6), dp(6), dp(6))
        val lpCard = LinearLayout.LayoutParams(MATCH, WRAP)
        lpCard.topMargin = dp(12)

        val lista = Categorias.lista(this)
        lista.forEachIndexed { i, c ->
            val f = LinearLayout(this)
            f.orientation = LinearLayout.HORIZONTAL
            f.gravity = Gravity.CENTER_VERTICAL
            f.setPadding(0, dp(8), 0, dp(8))

            val punto = View(this)
            punto.background = circulo(c.color, false)
            val lpP = LinearLayout.LayoutParams(dp(16), dp(16))
            lpP.marginEnd = dp(12)
            f.addView(punto, lpP)

            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(texto(c.nombre, 15f, Ui.TXT, true))
            val n = Store.contarCategoria(this, c.nombre)
            val det = (if (n == 1) "1 gasto" else "$n gastos") +
                (if (c.meta > 0) " · meta ${Fmt.money(c.meta)}/mes" else "") +
                (if (c.notaObligatoria) " · nota obligatoria" else "")
            col.addView(texto(det, 12f, Ui.SUB))
            f.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))

            val arriba = botonChico("↑")
            arriba.alpha = if (i == 0) 0.25f else 1f
            arriba.setOnClickListener { Categorias.mover(this, c.nombre, -1); render() }
            val abajo = botonChico("↓")
            abajo.alpha = if (i == lista.size - 1) 0.25f else 1f
            abajo.setOnClickListener { Categorias.mover(this, c.nombre, 1); render() }
            f.addView(arriba)
            f.addView(abajo)

            f.setOnClickListener { editar(c) }
            card.addView(f)
        }
        root.addView(card, lpCard)

        val nueva = Button(this)
        nueva.text = "+ Nueva categoría"
        nueva.isAllCaps = false
        nueva.textSize = 15f
        nueva.setTextColor(Ui.TXT)
        val bgB = GradientDrawable()
        bgB.setColor(Ui.ACENTO)
        bgB.cornerRadius = dp(12).toFloat()
        nueva.background = bgB
        nueva.setOnClickListener { editar(null) }
        val lpN = LinearLayout.LayoutParams(MATCH, dp(50))
        lpN.topMargin = dp(16)
        root.addView(nueva, lpN)
    }

    private fun editar(original: Categoria?) {
        val builder = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        val ctx = builder.context
        val todas = Categorias.lista(this)

        val cont = LinearLayout(ctx)
        cont.orientation = LinearLayout.VERTICAL
        cont.setPadding(dp(20), dp(8), dp(20), 0)

        val nombre = EditText(ctx)
        nombre.hint = "Nombre (puedes usar emojis)"
        nombre.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        nombre.setText(original?.nombre ?: "")
        cont.addView(nombre)

        val lblColor = TextView(ctx)
        lblColor.text = "Color"
        lblColor.setPadding(0, dp(12), 0, dp(6))
        cont.addView(lblColor)

        val usados = todas.filter { it.nombre != original?.nombre }.map { it.color }
        var colorSel = original?.color ?: (Categorias.PALETA.firstOrNull { it !in usados } ?: Categorias.PALETA[0])
        val fila = LinearLayout(ctx)
        fila.orientation = LinearLayout.HORIZONTAL
        val vistas = mutableListOf<View>()
        for (col in Categorias.PALETA) {
            val v = View(ctx)
            v.background = circulo(col, col == colorSel)
            val lp = LinearLayout.LayoutParams(dp(34), dp(34))
            lp.marginEnd = dp(8)
            v.setOnClickListener {
                colorSel = col
                vistas.forEachIndexed { k, w -> w.background = circulo(Categorias.PALETA[k], Categorias.PALETA[k] == colorSel) }
            }
            vistas.add(v)
            fila.addView(v, lp)
        }
        val hs = HorizontalScrollView(ctx)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(fila)
        cont.addView(hs)

        val lblMeta = TextView(ctx)
        lblMeta.text = "Meta mensual: lo máximo que planeas gastar (opcional)"
        lblMeta.setPadding(0, dp(12), 0, 0)
        cont.addView(lblMeta)
        val meta = EditText(ctx)
        meta.hint = "Ej. 150"
        meta.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        if (original != null && original.meta > 0) meta.setText(String.format(java.util.Locale.US, "%.2f", original.meta))
        cont.addView(meta)

        val palabras = EditText(ctx)
        palabras.hint = "Palabras para la voz (ej. pupusas, almuerzo)"
        palabras.inputType = InputType.TYPE_CLASS_TEXT
        palabras.setText(original?.palabras ?: "")
        cont.addView(palabras)

        val chkW = CheckBox(ctx)
        chkW.text = "Mostrar en el widget de metas (máx. 4)"
        chkW.isChecked = original?.enWidget ?: false
        cont.addView(chkW)

        val chk = CheckBox(ctx)
        chk.text = "Nota obligatoria al registrar un gasto"
        chk.isChecked = original?.notaObligatoria ?: false
        val lpChk = LinearLayout.LayoutParams(MATCH, WRAP)
        lpChk.topMargin = dp(12)
        cont.addView(chk, lpChk)

        builder
            .setTitle(if (original == null) "Nueva categoría" else "Editar categoría")
            .setView(cont)
            .setPositiveButton("Guardar", null)
            .setNegativeButton("Cancelar", null)
        if (original != null) builder.setNeutralButton("Borrar", null)
        val dlg = builder.create()

        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = nombre.text.toString().trim()
                val repetida = todas.any { it.nombre.equals(n, ignoreCase = true) && it.nombre != original?.nombre }
                when {
                    n.isEmpty() -> nombre.error = "Escribe un nombre"
                    repetida -> nombre.error = "Ya existe una categoría con ese nombre"
                    else -> {
                        val mt = meta.text.toString().trim()
                        val mv = (mt.toDoubleOrNull() ?: mt.replace(",", ".").toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                        Categorias.guardarUna(this, original?.nombre, Categoria(n, colorSel, chk.isChecked, mv, chkW.isChecked, palabras.text.toString().trim()))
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

    private fun borrar(c: Categoria) {
        val otras = Categorias.lista(this).filter { it.nombre != c.nombre }
        val tema = android.R.style.Theme_DeviceDefault_Dialog_Alert
        if (otras.isEmpty()) {
            AlertDialog.Builder(this, tema)
                .setMessage("Necesitas al menos una categoría.")
                .setPositiveButton("OK", null).show()
            return
        }
        val n = Store.contarCategoria(this, c.nombre)
        if (n == 0) {
            AlertDialog.Builder(this, tema)
                .setTitle("¿Borrar \"${c.nombre}\"?")
                .setPositiveButton("Borrar") { _, _ -> Categorias.borrar(this, c.nombre, null); render() }
                .setNegativeButton("Cancelar", null).show()
        } else {
            val nombres = otras.map { it.nombre }.toTypedArray()
            AlertDialog.Builder(this, tema)
                .setTitle("\"${c.nombre}\" tiene ${if (n == 1) "1 gasto" else "$n gastos"}. ¿A qué categoría los paso?")
                .setItems(nombres) { _, which ->
                    Categorias.borrar(this, c.nombre, nombres[which])
                    render()
                }
                .setNegativeButton("Cancelar", null).show()
        }
    }
}
