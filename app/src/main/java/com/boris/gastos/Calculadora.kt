package com.boris.gastos

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** El campo de monto también suma y resta: "120+35.50-10" → 145.50 */
object Calculadora {

    /** Evalúa sumas, restas, multiplicaciones y divisiones. null si la operación no es válida. */
    fun evaluar(texto: String, conMultiplicar: Boolean = false): Double? {
        var t = texto.replace(" ", "").replace("$", "").replace("×", "*").replace("x", "*").replace("X", "*")
            .replace("÷", "/").replace("−", "-")
        if (t.isEmpty()) return null
        // "1,250.50" → coma de miles; "12,50" → coma decimal
        t = if (t.contains('.') && t.contains(',')) t.replace(",", "") else t.replace(',', '.')
        val ops = if (conMultiplicar) "+-*/" else "+-"
        while (t.isNotEmpty() && t.last() in ops) t = t.dropLast(1)   // "120+" mientras escribes
        val permitidos = if (conMultiplicar) "0123456789.+-*/()" else "0123456789.+-"
        if (t.isEmpty() || t.any { it !in permitidos }) return null
        return try {
            val p = Parser(t)
            val v = p.expr()
            if (p.i != t.length || v.isNaN() || v.isInfinite()) null else Math.round(v * 100) / 100.0
        } catch (e: Exception) { null }
    }

    private class Parser(val s: String) {
        var i = 0
        fun expr(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]; val r = term()
                v = if (op == '+') v + r else v - r
            }
            return v
        }
        fun term(): Double {
            var v = factor()
            while (i < s.length && (s[i] == '*' || s[i] == '/')) {
                val op = s[i++]; val r = factor()
                v = if (op == '*') v * r else v / r
            }
            return v
        }
        fun factor(): Double {
            if (i < s.length && s[i] == '-') { i++; return -factor() }
            if (i < s.length && s[i] == '(') {
                i++; val v = expr()
                if (i < s.length && s[i] == ')') i++
                return v
            }
            val ini = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return s.substring(ini, i).toDouble()
        }
    }

    fun esOperacion(texto: String) = texto.drop(1).any { it in "+-" }

    /**
     * Convierte el campo en calculadora de sumas y restas: botones + y − y debajo el resultado en vivo.
     */
    fun preparar(ctx: Context, campo: EditText, cont: LinearLayout) {
        campo.inputType = InputType.TYPE_CLASS_PHONE
        campo.hint = "Monto ($) · puedes sumar o restar: 120+35-10"

        val fila = LinearLayout(ctx)
        fila.orientation = LinearLayout.HORIZONTAL
        for ((etq, signo) in listOf("+" to "+", "−" to "-")) {
            val b = TextView(ctx)
            b.text = etq
            b.textSize = 18f
            b.gravity = Gravity.CENTER
            b.setTextColor(Ui.TXT)
            val g = GradientDrawable(); g.setColor(Ui.PISTA); g.cornerRadius = Ui.dp(ctx, 10).toFloat()
            b.background = g
            b.setOnClickListener {
                val txt = campo.text
                if (signo.isEmpty()) {
                    if (txt.isNotEmpty()) txt.delete(txt.length - 1, txt.length)
                } else {
                    if (txt.isNotEmpty() && txt.last() in "+-") txt.replace(txt.length - 1, txt.length, signo)
                    else if (txt.isNotEmpty() || signo == "-") txt.append(signo)
                }
                campo.setSelection(campo.text.length)
            }
            val lp = LinearLayout.LayoutParams(0, Ui.dp(ctx, 40), 1f)
            lp.marginEnd = Ui.dp(ctx, 6)
            fila.addView(b, lp)
        }
        val lpF = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lpF.topMargin = Ui.dp(ctx, 4)
        val pos = cont.indexOfChild(campo) + 1
        cont.addView(fila, pos, lpF)

        val resultado = TextView(ctx)
        resultado.textSize = 15f
        resultado.setTextColor(Ui.VERDE)
        resultado.setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 4), 0, 0)
        cont.addView(resultado, pos + 1)

        fun actualizar() {
            val t = campo.text.toString()
            resultado.text = if (esOperacion(t)) evaluar(t)?.let { "= " + Fmt.money(it) } ?: "Operación incompleta" else ""
            resultado.visibility = if (resultado.text.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
        }
        campo.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { actualizar() }
        })
        actualizar()
    }
}
