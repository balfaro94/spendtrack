package com.boris.gastos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.min
import kotlin.math.roundToInt

object Ui {
    val BG = 0xFF101418.toInt()
    val CARD = 0xFF1B2128.toInt()
    val TXT = 0xFFFFFFFF.toInt()
    val SUB = 0xFF9AA4AE.toInt()
    val VERDE = 0xFF4CAF50.toInt()
    val ROJO = 0xFFEF5350.toInt()
    val ACENTO = 0xFF26A69A.toInt()
    val PISTA = 0xFF2C343C.toInt()
    val BARRA = 0xFFFF8A65.toInt()

    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()
}

object Draw {
    fun donut(c: Canvas, rect: RectF, valores: List<Float>, colores: List<Int>, grosor: Float, fondo: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = grosor
        val r = RectF(rect.left + grosor / 2, rect.top + grosor / 2, rect.right - grosor / 2, rect.bottom - grosor / 2)
        p.color = fondo
        c.drawArc(r, 0f, 360f, false, p)
        val total = valores.sum()
        if (total <= 0f) return
        var inicio = -90f
        for (i in valores.indices) {
            val barrido = valores[i] / total * 360f
            p.color = colores[i]
            c.drawArc(r, inicio, barrido, false, p)
            inicio += barrido
        }
    }

    fun centro(c: Canvas, cx: Float, cy: Float, s: Float, t1: String, t2: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.textAlign = Paint.Align.CENTER
        p.color = Ui.TXT
        p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = when {
            t1.length > 8 -> s * 0.095f
            t1.length > 5 -> s * 0.13f
            else -> s * 0.2f
        }
        // que el texto quepa dentro del aro
        val maxAncho = s * 0.62f
        val ancho = p.measureText(t1)
        if (ancho > maxAncho) p.textSize = p.textSize * maxAncho / ancho
        c.drawText(t1, cx, cy + p.textSize * 0.35f - (if (t2.isEmpty()) 0f else 0f), p)
        if (t2.isEmpty()) return
        p.typeface = Typeface.DEFAULT
        p.color = Ui.SUB
        p.textSize = s * 0.085f
        c.drawText(t2, cx, cy + s * 0.18f, p)
    }

    /** Ingreso = 100%. Devuelve porciones gastado (rojo) / restante (verde). */
    fun porcionesIngreso(gastado: Double, ingreso: Double): Pair<List<Float>, List<Int>> = when {
        ingreso <= 0 -> if (gastado > 0) Pair(listOf(1f), listOf(Ui.ROJO)) else Pair(emptyList(), emptyList())
        gastado >= ingreso -> Pair(listOf(1f), listOf(Ui.ROJO))
        else -> Pair(listOf(gastado.toFloat(), (ingreso - gastado).toFloat()), listOf(Ui.ROJO, Ui.VERDE))
    }

    fun textoIngreso(gastado: Double, ingreso: Double): Pair<String, String> =
        if (ingreso <= 0) Pair("—", "sin ingresos")
        else Pair("${((ingreso - gastado) / ingreso * 100).roundToInt()}%", "restante")

    fun bitmapDona(valores: List<Float>, colores: List<Int>, t1: String, t2: String, size: Int, grosor: Float = 0.15f): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        donut(c, RectF(0f, 0f, size.toFloat(), size.toFloat()), valores, colores, size * grosor, Ui.PISTA)
        centro(c, size / 2f, size / 2f, size.toFloat(), t1, t2)
        return bmp
    }

    fun widgetBitmap(gastado: Double, ingreso: Double, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val (v, col) = porcionesIngreso(gastado, ingreso)
        donut(c, RectF(0f, 0f, size.toFloat(), size.toFloat()), v, col, size * 0.15f, Ui.PISTA)
        val (t1, t2) = textoIngreso(gastado, ingreso)
        centro(c, size / 2f, size / 2f, size.toFloat(), t1, t2)
        return bmp
    }
}

class DonutView(c: Context) : View(c) {
    var valores: List<Float> = emptyList()
    var colores: List<Int> = emptyList()
    var centro1 = ""
    var centro2 = ""

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = min(width, height).toFloat()
        val l = (width - s) / 2f
        val t = (height - s) / 2f
        Draw.donut(canvas, RectF(l, t, l + s, t + s), valores, colores, s * 0.15f, Ui.PISTA)
        Draw.centro(canvas, width / 2f, height / 2f, s, centro1, centro2)
    }
}

class BarView(c: Context) : View(c) {
    var valores: List<Float> = emptyList()
    var etiquetas: List<String> = emptyList()
    var linea: Float? = null
    var resaltar = -1
    var mostrarValores = false
    var color = Ui.BARRA

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (valores.isEmpty()) return
        val d = resources.displayMetrics.density
        val abajo = 18 * d
        val arriba = if (mostrarValores) 16 * d else 6 * d
        val h = height - abajo - arriba
        val w = width.toFloat()
        var max = valores.maxOrNull() ?: 0f
        linea?.let { if (it > max) max = it }
        if (max <= 0f) max = 1f
        val n = valores.size
        val slot = w / n
        val ancho = slot * 0.7f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG)
        tp.textAlign = Paint.Align.CENTER
        tp.textSize = 10 * d

        for (i in valores.indices) {
            val v = valores[i]
            val x = i * slot + (slot - ancho) / 2
            if (v > 0f) {
                val bh = v / max * h
                val lim = linea
                p.color = when {
                    lim != null && v > lim -> Ui.ROJO
                    i == resaltar -> Ui.ACENTO
                    else -> color
                }
                canvas.drawRoundRect(RectF(x, arriba + h - bh, x + ancho, arriba + h), 3 * d, 3 * d, p)
                if (mostrarValores) {
                    tp.color = Ui.TXT
                    canvas.drawText(Fmt.corto(v.toDouble()), x + ancho / 2, arriba + h - bh - 4 * d, tp)
                }
            }
            if (i < etiquetas.size && (n <= 12 || i == 0 || (i + 1) % 5 == 0)) {
                tp.color = if (i == resaltar) Ui.TXT else Ui.SUB
                canvas.drawText(etiquetas[i], i * slot + slot / 2, height - 4 * d, tp)
            }
        }

        linea?.let {
            val y = arriba + h - it / max * h
            p.color = Ui.VERDE
            p.strokeWidth = 2 * d
            p.style = Paint.Style.STROKE
            p.pathEffect = DashPathEffect(floatArrayOf(8 * d, 6 * d), 0f)
            canvas.drawLine(0f, y, w, y, p)
        }
    }
}
