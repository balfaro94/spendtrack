package com.boris.gastos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class Movimiento(
    val id: Long,
    val tipo: String,          // "gasto", "ingreso", "pago" (pago de tarjeta) o "prestamo" (cuenta dividida, me deben)
    val monto: Double,
    val categoria: String,
    val nota: String,
    val fecha: Long,
    val fuente: String = Fuentes.EFECTIVO,  // de dónde sale (gasto/pago) o a dónde entra (ingreso); "" = externa
    val destino: String = ""                // pago: tarjeta que recibe el pago
)

object Store {
    private const val PREFS = "gastos"
    private const val KEY = "movimientos"

    fun all(ctx: Context): MutableList<Movimiento> {
        val s = Modo.datos(ctx).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(s)
        val out = mutableListOf<Movimiento>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                Movimiento(
                    o.getLong("id"), o.getString("tipo"), o.getDouble("monto"),
                    o.optString("categoria", ""), o.optString("nota", ""), o.getLong("fecha"),
                    o.optString("fuente", Fuentes.EFECTIVO), o.optString("destino", "")
                )
            )
        }
        return out
    }

    fun save(ctx: Context, list: List<Movimiento>) {
        val arr = JSONArray()
        for (m in list) {
            val o = JSONObject()
            o.put("id", m.id); o.put("tipo", m.tipo); o.put("monto", m.monto)
            o.put("categoria", m.categoria); o.put("nota", m.nota); o.put("fecha", m.fecha)
            o.put("fuente", m.fuente); o.put("destino", m.destino)
            arr.put(o)
        }
        Modo.datos(ctx).edit().putString(KEY, arr.toString()).apply()
        GastosWidget.refresh(ctx)
    }

    fun add(ctx: Context, m: Movimiento) {
        val l = all(ctx); l.add(m); save(ctx, l)
    }

    fun update(ctx: Context, m: Movimiento) {
        save(ctx, all(ctx).map { if (it.id == m.id) m else it })
    }

    /** Cambia la categoría de todos los gastos que tenían [de] a [a]. */
    fun moverCategoria(ctx: Context, de: String, a: String) {
        save(ctx, all(ctx).map { if (it.tipo == "gasto" && it.categoria == de) it.copy(categoria = a) else it })
    }

    fun contarCategoria(ctx: Context, nombre: String) =
        all(ctx).count { it.tipo == "gasto" && it.categoria == nombre }

    /** Busca un movimiento igual (tipo, monto, cuenta, categoría o destino) del mismo día. */
    fun posibleDuplicado(ctx: Context, m: Movimiento): Movimiento? {
        val dia = java.util.Calendar.getInstance().apply { timeInMillis = m.fecha }
        fun mismoDia(t: Long): Boolean {
            val c = java.util.Calendar.getInstance().apply { timeInMillis = t }
            return c.get(java.util.Calendar.YEAR) == dia.get(java.util.Calendar.YEAR) &&
                c.get(java.util.Calendar.DAY_OF_YEAR) == dia.get(java.util.Calendar.DAY_OF_YEAR)
        }
        return all(ctx).filter {
            it.id != m.id && it.tipo == m.tipo && abs(it.monto - m.monto) < 0.005 && it.fuente == m.fuente &&
                (m.tipo != "gasto" || it.categoria == m.categoria) &&
                (m.tipo != "pago" || it.destino == m.destino) &&
                mismoDia(it.fecha)
        }.maxByOrNull { it.id }
    }

    fun descripcionCorta(ctx: Context, m: Movimiento): String {
        val hora = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(java.util.Date(m.id))
        val que = when (m.tipo) {
            "gasto" -> m.categoria
            "pago" -> "transferencia a ${Fuentes.nombre(ctx, m.destino)}"
            else -> "ingreso"
        }
        return "${Fmt.money(m.monto)} · $que · ${Fuentes.nombre(ctx, m.fuente)}" +
            (if (m.nota.isNotBlank()) " · ${m.nota}" else "") + " (registrado a las $hora)"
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

    // ---------- saldo que pasa de un mes al siguiente ----------
    fun arrastreAutomatico(ctx: Context) =
        ctx.getSharedPreferences("gastos", Context.MODE_PRIVATE).getBoolean("arrastreAuto", true)

    /** null = todavía no se ha decidido (modo manual). */
    fun arrastreDecidido(ctx: Context, mes: Int): Boolean? {
        if (arrastreAutomatico(ctx)) return true
        val p = ctx.getSharedPreferences("gastos", Context.MODE_PRIVATE)
        return if (p.contains("arrastre_$mes")) p.getBoolean("arrastre_$mes", false) else null
    }

    fun decidirArrastre(ctx: Context, mes: Int, si: Boolean) =
        ctx.getSharedPreferences("gastos", Context.MODE_PRIVATE).edit().putBoolean("arrastre_$mes", si).apply()

    /** Lo que sobró hasta antes de [mes] (solo lo positivo), según lo que decidiste arrastrar cada mes. */
    fun saldoAnterior(ctx: Context, list: List<Movimiento>, mes: Int, ignorarDecisionDelMes: Boolean = false): Double {
        if (list.isEmpty()) return 0.0
        val inicio = list.minOf { monthKey(it.fecha) }
        var corrido = 0.0
        for (k in inicio until mes) {
            val del = delMes(list, k)
            val base = (if (arrastreDecidido(ctx, k) == true) corrido else 0.0) + ingresos(del) - gastos(del)
            corrido = base.coerceAtLeast(0.0)
        }
        return if (ignorarDecisionDelMes || arrastreDecidido(ctx, mes) == true) corrido else 0.0
    }

    fun delMes(list: List<Movimiento>, key: Int) = list.filter { monthKey(it.fecha) == key }

    fun ingresos(list: List<Movimiento>) = list.filter { it.tipo == "ingreso" }.sumOf { it.monto }
    /** "prestamo" = lo que pagué por otros en una cuenta dividida: sale de mi dinero, así que cuenta como gastado. */
    fun esSalida(m: Movimiento) = m.tipo == "gasto" || m.tipo == "prestamo"
    fun gastos(list: List<Movimiento>) = list.filter { esSalida(it) }.sumOf { it.monto }
}

object Fmt {
    private val MESES = arrayOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    fun money(d: Double): String =
        (if (d < 0) "-" else "") + String.format(Locale.US, "$%,.2f", abs(d))

    /** Sin centavos: lo disponible redondea hacia abajo y lo pasado hacia arriba (para no dar de más). */
    fun entero(d: Double): String =
        if (d < 0) "-$" + String.format(Locale.US, "%,d", Math.ceil(-d).toLong())
        else "$" + String.format(Locale.US, "%,d", Math.floor(d).toLong())

    fun corto(d: Double): String =
        if (d >= 1000) String.format(Locale.US, "$%.1fk", d / 1000) else String.format(Locale.US, "$%.0f", d)

    fun mes(k: Int) = "${MESES[k % 12]} ${k / 12}"
    fun mesCorto(k: Int) = MESES[k % 12].take(3)
}
