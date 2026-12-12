package com.boris.gastos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Cuenta que pagó otra persona: solo sirve para repartir y mandar el detalle. No toca tu dinero. */
data class CuentaAmigo(
    val id: Long,
    val concepto: String,
    val fecha: Long,
    val pagador: String,
    val partes: List<Pair<String, Double>>
) {
    val total: Double get() = partes.sumOf { it.second }
}

object CuentasAmigos {
    private const val PREFS = "gastos"
    private const val KEY = "cuentasAmigos"

    fun lista(ctx: Context): List<CuentaAmigo> {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(s)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val ps = o.getJSONArray("partes")
            CuentaAmigo(
                o.getLong("id"), o.optString("concepto", ""), o.getLong("fecha"), o.optString("pagador", ""),
                (0 until ps.length()).map { j -> val p = ps.getJSONObject(j); Pair(p.getString("n"), p.getDouble("m")) }
            )
        }.sortedByDescending { it.fecha }
    }

    private fun guardar(ctx: Context, l: List<CuentaAmigo>) {
        val arr = JSONArray()
        for (c in l) {
            val o = JSONObject()
            o.put("id", c.id); o.put("concepto", c.concepto); o.put("fecha", c.fecha); o.put("pagador", c.pagador)
            val ps = JSONArray()
            for ((n, m) in c.partes) { val p = JSONObject(); p.put("n", n); p.put("m", m); ps.put(p) }
            o.put("partes", ps)
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun agregar(ctx: Context, c: CuentaAmigo) = guardar(ctx, lista(ctx) + c)
    fun reemplazar(ctx: Context, c: CuentaAmigo) = guardar(ctx, lista(ctx).map { if (it.id == c.id) c else it })
    fun borrar(ctx: Context, id: Long) = guardar(ctx, lista(ctx).filter { it.id != id })

    fun mensaje(c: CuentaAmigo): String {
        val df = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val iguales = c.partes.size > 1 && c.partes.all { kotlin.math.abs(it.second - c.partes[0].second) < 0.015 }
        val sb = StringBuilder()
        sb.append("🧾 *Cuenta: ${c.concepto.ifBlank { "Sin descripción" }}*\n")
        sb.append("📅 ${df.format(Date(c.fecha))}\n")
        sb.append("💵 Total: *${Fmt.money(c.total)}* entre *${c.partes.size} personas*\n")
        sb.append("💳 Pagó: *${c.pagador}*\n\n")
        sb.append("*Lo que le toca a cada quien:*\n")
        for ((n, m) in c.partes) sb.append("• $n: *${Fmt.money(m)}*\n")
        sb.append("\n")
        if (iguales) sb.append("_Partes iguales: ${Fmt.money(c.partes[0].second)} cada uno._\n")
        sb.append("✅ Suma de todas las partes: ${Fmt.money(c.total)} (el total exacto, nada extra).\n")
        sb.append("\nCada quien le paga su parte a *${c.pagador}*. ¡Gracias! 🙌")
        return sb.toString()
    }
}
