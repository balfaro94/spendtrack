package com.boris.gastos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class Movimiento(
    val id: Long,
    val tipo: String,          // "gasto" o "ingreso"
    val monto: Double,
    val categoria: String,
    val nota: String,
    val fecha: Long
)

object Categorias {
    val lista = listOf(
        "Comida yo",
        "Dates",
        "Transporte",
        "Servicios",
        "Supermercado",
        "Yessi \u2764\uFE0F",
        "Otros"
    )
    const val OTROS = "Otros"

    /** Nombres viejos -> nuevos, para que lo ya registrado no se pierda. */
    private val renombres = mapOf(
        "Comida in couple / Dates" to "Dates",
        "For Yessi <3" to "Yessi \u2764\uFE0F",
        "Gym" to OTROS
    )

    fun migrar(m: Movimiento): Movimiento {
        val nuevo = renombres[m.categoria] ?: return m
        val nota = if (m.categoria == "Gym" && m.nota.isEmpty()) "Gym" else m.nota
        return m.copy(categoria = nuevo, nota = nota)
    }
    private val colores = listOf(
        0xFFFF7043.toInt(), 0xFFEC407A.toInt(), 0xFF42A5F5.toInt(), 0xFFFFCA28.toInt(),
        0xFF66BB6A.toInt(), 0xFFE53935.toInt(), 0xFF78909C.toInt()
    )

    fun color(c: String): Int {
        val i = lista.indexOf(c)
        return if (i >= 0) colores[i] else 0xFF9E9E9E.toInt()
    }
}

object Store {
    private const val PREFS = "gastos"
    private const val KEY = "movimientos"

    fun all(ctx: Context): MutableList<Movimiento> {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(s)
        val out = mutableListOf<Movimiento>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Categorias.migrar(
                Movimiento(
                    o.getLong("id"), o.getString("tipo"), o.getDouble("monto"),
                    o.optString("categoria", ""), o.optString("nota", ""), o.getLong("fecha")
                )
            ))
        }
        return out
    }

    private fun save(ctx: Context, list: List<Movimiento>) {
        val arr = JSONArray()
        for (m in list) {
            val o = JSONObject()
            o.put("id", m.id); o.put("tipo", m.tipo); o.put("monto", m.monto)
            o.put("categoria", m.categoria); o.put("nota", m.nota); o.put("fecha", m.fecha)
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        GastosWidget.refresh(ctx)
    }

    fun add(ctx: Context, m: Movimiento) {
        val l = all(ctx); l.add(m); save(ctx, l)
    }

    fun update(ctx: Context, m: Movimiento) {
        save(ctx, all(ctx).map { if (it.id == m.id) m else it })
    }

    fun delete(ctx: Context, id: Long) {
        save(ctx, all(ctx).filter { it.id != id })
    }

    /** Mes como número único: año*12 + mes(0-11) */
    fun monthKey(millis: Long): Int {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        return c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)
    }

    fun delMes(list: List<Movimiento>, key: Int) = list.filter { monthKey(it.fecha) == key }

    fun ingresos(list: List<Movimiento>) = list.filter { it.tipo == "ingreso" }.sumOf { it.monto }
    fun gastos(list: List<Movimiento>) = list.filter { it.tipo == "gasto" }.sumOf { it.monto }
}

object Fmt {
    private val MESES = arrayOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    fun money(d: Double): String =
        (if (d < 0) "-" else "") + String.format(Locale.US, "$%,.2f", abs(d))

    fun corto(d: Double): String =
        if (d >= 1000) String.format(Locale.US, "$%.1fk", d / 1000) else String.format(Locale.US, "$%.0f", d)

    fun mes(k: Int) = "${MESES[k % 12]} ${k / 12}"
    fun mesCorto(k: Int) = MESES[k % 12].take(3)
}
