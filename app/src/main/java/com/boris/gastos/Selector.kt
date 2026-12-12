package com.boris.gastos

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView

/** Selector con aspecto de caja: borde visible y la flechita ▾ junto al texto. */
class SelectorAdapter(ctx: Context, items: List<String>) :
    ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, items) {

    init { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val t = (convertView as? TextView) ?: TextView(context)
        t.text = (getItem(position) ?: "") + "   ▾"
        t.textSize = 16f
        t.setTextColor(Ui.TXT)
        t.maxLines = 2
        val p = Ui.dp(context, 12)
        t.setPadding(p, p, p, p)
        return t
    }
}

object Selector {
    fun caja(ctx: Context): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(0xFF222A31.toInt())
        g.setStroke(Ui.dp(ctx, 1), 0xFF56626D.toInt())
        g.cornerRadius = Ui.dp(ctx, 10).toFloat()
        return g
    }

    /** Crea el selector ya con estilo. */
    fun crear(ctx: Context, items: List<String>): Spinner {
        val sp = Spinner(ctx)
        sp.adapter = SelectorAdapter(ctx, items)
        sp.background = caja(ctx)
        sp.setPadding(0, 0, 0, 0)
        val lp = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = Ui.dp(ctx, 4)
        lp.bottomMargin = Ui.dp(ctx, 4)
        sp.layoutParams = lp
        return sp
    }
}
