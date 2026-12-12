package com.boris.gastos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Fuente de dinero: una cuenta (efectivo / débito) o una tarjeta de crédito.
 * Para tarjetas, [limite] es el disponible máximo que el usuario decide (su tope de gasto).
 */
data class Fuente(
    val id: String,
    val nombre: String,
    val banco: String,
    val tipo: String,      // "cuenta" o "credito"
    val color: Int,
    val limite: Double,
    val apodos: String = ""   // para el asistente de voz, separados por coma (ej. "negra, la black")
) {
    val esCredito: Boolean get() = tipo == "credito"
    fun etiqueta(): String = if (banco.isBlank()) nombre else "$nombre · $banco"
}

object Fuentes {
    const val EFECTIVO = "efectivo"
    const val CUENTA = "cuenta"
    const val CREDITO = "credito"
    private const val PREFS = "gastos"
    private const val KEY = "fuentes"

    fun lista(ctx: Context): List<Fuente> {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (s == null) {
            val l = listOf(Fuente(EFECTIVO, "Efectivo / Débito", "", CUENTA, Ui.ACENTO, 0.0))
            guardar(ctx, l)
            return l
        }
        val arr = JSONArray(s)
        val out = mutableListOf<Fuente>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                Fuente(
                    o.getString("id"), o.getString("nombre"), o.optString("banco", ""),
                    o.optString("tipo", CUENTA), o.getInt("color"), o.optDouble("limite", 0.0),
                    o.optString("apodos", "")
                )
            )
        }
        return out
    }

    fun cuentas(ctx: Context) = lista(ctx).filter { !it.esCredito }
    fun tarjetas(ctx: Context) = lista(ctx).filter { it.esCredito }

    fun buscar(ctx: Context, id: String) = lista(ctx).firstOrNull { it.id == id }

    fun nombre(ctx: Context, id: String): String =
        if (id.isEmpty()) "Otra cuenta" else buscar(ctx, id)?.etiqueta() ?: "Fuente borrada"

    fun color(ctx: Context, id: String): Int = buscar(ctx, id)?.color ?: 0xFF9E9E9E.toInt()

    fun guardar(ctx: Context, l: List<Fuente>) {
        val arr = JSONArray()
        for (f in l) {
            val o = JSONObject()
            o.put("id", f.id); o.put("nombre", f.nombre); o.put("banco", f.banco)
            o.put("tipo", f.tipo); o.put("color", f.color); o.put("limite", f.limite); o.put("apodos", f.apodos)
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        GastosWidget.refresh(ctx)
    }

    fun guardarUna(ctx: Context, f: Fuente) {
        val l = lista(ctx).toMutableList()
        val i = l.indexOfFirst { it.id == f.id }
        if (i >= 0) l[i] = f else l.add(f)
        guardar(ctx, l)
    }

    fun mover(ctx: Context, id: String, delta: Int) {
        val l = lista(ctx).toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= l.size) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        guardar(ctx, l)
    }

    fun contarMovimientos(ctx: Context, id: String) =
        Store.all(ctx).count { it.fuente == id || it.destino == id }

    /** Borra la fuente y pasa sus movimientos a [moverA]. */
    fun borrar(ctx: Context, id: String, moverA: Fuente?) {
        if (moverA != null) {
            val nuevos = Store.all(ctx).mapNotNull { m ->
                when {
                    m.tipo == "pago" && m.destino == id ->
                        if (moverA.esCredito) m.copy(destino = moverA.id) else null
                    m.tipo == "pago" && m.fuente == id ->
                        m.copy(fuente = if (moverA.esCredito) "" else moverA.id)
                    m.fuente == id -> m.copy(fuente = moverA.id)
                    else -> m
                }
            }
            Store.save(ctx, nuevos)
        }
        guardar(ctx, lista(ctx).filter { it.id != id })
    }

    // ---------- saldos (acumulados, no por mes) ----------

    /** Tarjeta: lo gastado menos lo pagado. Negativo = saldo a favor. */
    fun usado(f: Fuente, movs: List<Movimiento>): Double =
        movs.filter { (Store.esSalida(it) || it.tipo == "pago") && it.fuente == f.id }.sumOf { it.monto } -
            movs.filter { it.tipo == "pago" && it.destino == f.id }.sumOf { it.monto }

    /** Cuánto queda disponible en la fuente. */
    fun disponible(f: Fuente, movs: List<Movimiento>): Double =
        if (f.esCredito) f.limite - usado(f, movs)
        else movs.filter { it.tipo == "ingreso" && it.fuente == f.id }.sumOf { it.monto } +
            movs.filter { it.tipo == "pago" && it.destino == f.id }.sumOf { it.monto } -
            movs.filter { (Store.esSalida(it) || it.tipo == "pago") && it.fuente == f.id }.sumOf { it.monto }

    /** Lo que ha entrado a una cuenta (para dibujar su gráfico). */
    fun entradas(f: Fuente, movs: List<Movimiento>): Double =
        movs.filter { it.tipo == "ingreso" && it.fuente == f.id }.sumOf { it.monto }
}
