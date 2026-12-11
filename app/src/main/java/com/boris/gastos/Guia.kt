package com.boris.gastos

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Un paso de la guía: qué resaltar y qué decir. [vista] null = mensaje centrado. */
class PasoGuia(val vista: () -> View?, val titulo: String, val texto: String)

/**
 * Tutorial sobre la pantalla real: oscurece todo, deja "iluminado" el botón o sección
 * y muestra un globo con "Aquí puedes…".
 */
@SuppressLint("ViewConstructor")
class GuiaOverlay(
    ctx: Context,
    private val pasos: List<PasoGuia>,
    private val antesDeMostrar: (View, () -> Unit) -> Unit,   // para hacer scroll hasta la vista
    private val alTerminar: () -> Unit
) : FrameLayout(ctx) {

    private var i = 0
    private var hueco: RectF? = null
    private val sombra = Paint().apply { color = 0xD9000000.toInt() }
    private val borrar = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
    private val aro = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Ui.ACENTO; strokeWidth = dp(3).toFloat()
    }
    private val globo = LinearLayout(ctx)
    private val tTitulo = TextView(ctx)
    private val tTexto = TextView(ctx)
    private val tContador = TextView(ctx)
    private val bSiguiente = TextView(ctx)

    init {
        setWillNotDraw(false)
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        isClickable = true

        globo.orientation = LinearLayout.VERTICAL
        val g = GradientDrawable()
        g.setColor(0xFFFFFFFF.toInt())
        g.cornerRadius = dp(16).toFloat()
        globo.background = g
        globo.setPadding(dp(16), dp(14), dp(16), dp(12))
        globo.elevation = dp(8).toFloat()

        tTitulo.textSize = 17f
        tTitulo.setTextColor(0xFF101418.toInt())
        tTitulo.setTypeface(tTitulo.typeface, Typeface.BOLD)
        globo.addView(tTitulo)
        tTexto.textSize = 14f
        tTexto.setTextColor(0xFF37424D.toInt())
        tTexto.setLineSpacing(0f, 1.15f)
        tTexto.setPadding(0, dp(4), 0, dp(10))
        globo.addView(tTexto)

        val fila = LinearLayout(ctx)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        val saltar = TextView(ctx)
        saltar.text = "Saltar"
        saltar.textSize = 14f
        saltar.setTextColor(0xFF6B7680.toInt())
        saltar.setPadding(0, dp(8), dp(16), dp(8))
        saltar.setOnClickListener { terminar() }
        fila.addView(saltar)
        tContador.textSize = 12f
        tContador.setTextColor(0xFF9AA4AE.toInt())
        fila.addView(tContador, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        bSiguiente.textSize = 14f
        bSiguiente.setTextColor(0xFFFFFFFF.toInt())
        bSiguiente.setTypeface(bSiguiente.typeface, Typeface.BOLD)
        val bg = GradientDrawable()
        bg.setColor(Ui.ACENTO)
        bg.cornerRadius = dp(20).toFloat()
        bSiguiente.background = bg
        bSiguiente.setPadding(dp(18), dp(9), dp(18), dp(9))
        bSiguiente.setOnClickListener { siguiente() }
        fila.addView(bSiguiente)
        globo.addView(fila)

        addView(globo, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private fun dp(v: Int) = Ui.dp(context, v)

    fun empezar() { mostrar() }

    private fun siguiente() {
        i++
        if (i >= pasos.size) terminar() else mostrar()
    }

    private fun terminar() {
        (parent as? android.view.ViewGroup)?.removeView(this)
        alTerminar()
    }

    private fun mostrar() {
        val p = pasos[i]
        tTitulo.text = p.titulo
        tTexto.text = p.texto
        tContador.text = "${i + 1} de ${pasos.size}"
        bSiguiente.text = if (i == pasos.size - 1) "¡Listo!" else "Siguiente"
        val v = p.vista()
        if (v == null || v.width == 0) {
            hueco = null
            globo.visibility = View.INVISIBLE
            post { colocarGlobo() }
            invalidate()
            return
        }
        globo.visibility = View.INVISIBLE
        antesDeMostrar(v) {
            val a = IntArray(2); val b = IntArray(2)
            v.getLocationInWindow(a); getLocationInWindow(b)
            val m = dp(6).toFloat()
            hueco = RectF(a[0] - b[0] - m, a[1] - b[1] - m, a[0] - b[0] + v.width + m, a[1] - b[1] + v.height + m)
            invalidate()
            colocarGlobo()
        }
    }

    private fun colocarGlobo() {
        val lp = globo.layoutParams as LayoutParams
        lp.leftMargin = dp(16); lp.rightMargin = dp(16)
        globo.measure(
            MeasureSpec.makeMeasureSpec(width - dp(32), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val alto = globo.measuredHeight
        val h = hueco
        lp.gravity = Gravity.TOP
        lp.topMargin = when {
            h == null -> (height - alto) / 2
            h.bottom + dp(14) + alto < height - dp(16) -> (h.bottom + dp(14)).toInt()   // debajo
            h.top - dp(14) - alto > dp(16) -> (h.top - dp(14) - alto).toInt()          // arriba
            else -> (height - alto - dp(24))
        }
        globo.layoutParams = lp
        globo.visibility = View.VISIBLE
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), sombra)
        val h = hueco ?: return
        val r = dp(14).toFloat()
        canvas.drawRoundRect(h, r, r, borrar)
        canvas.drawRoundRect(h, r, r, aro)
    }

    // Toca dentro del globo funciona; el resto de la pantalla queda bloqueada mientras dura la guía
    override fun onTouchEvent(event: MotionEvent?): Boolean = true
}
