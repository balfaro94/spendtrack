package com.boris.gastos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Algo que una persona me debe. [movId] = préstamo ligado (cuenta dividida), 0 si fue manual. */
data class Cargo(val id: Long, val concepto: String, val monto: Double, val fecha: Long, val movId: Long, val grupo: Long = 0)

/** Abono que la persona me hizo. [movId] = ingreso que se creó en mi cuenta. */
data class Abono(val id: Long, val monto: Double, val fecha: Long, val movId: Long)

data class Deudor(
    val id: Long,
    val nombre: String,
    val archivado: Boolean,
    val cargos: List<Cargo>,
    val abonos: List<Abono>
) {
    val total: Double get() = cargos.sumOf { it.monto }
    val abonado: Double get() = abonos.sumOf { it.monto }
    val pendiente: Double get() = total - abonado
}

object Deudas {
    private const val PREFS = "gastos"
    private const val KEY = "deudores"

    fun lista(ctx: Context): List<Deudor> {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(s)
        val out = mutableListOf<Deudor>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val cs = o.optJSONArray("cargos") ?: JSONArray()
            val ab = o.optJSONArray("abonos") ?: JSONArray()
            val cargos = (0 until cs.length()).map {
                val c = cs.getJSONObject(it)
                Cargo(c.getLong("id"), c.optString("concepto", ""), c.getDouble("monto"), c.getLong("fecha"), c.optLong("movId", 0), c.optLong("grupo", 0))
            }
            val abonos = (0 until ab.length()).map {
                val a = ab.getJSONObject(it)
                Abono(a.getLong("id"), a.getDouble("monto"), a.getLong("fecha"), a.optLong("movId", 0))
            }
            out.add(Deudor(o.getLong("id"), o.getString("nombre"), o.optBoolean("archivado", false), cargos, abonos))
        }
        return out
    }

    private fun guardar(ctx: Context, l: List<Deudor>) {
        val arr = JSONArray()
        for (d in l) {
            val o = JSONObject()
            o.put("id", d.id); o.put("nombre", d.nombre); o.put("archivado", d.archivado)
            val cs = JSONArray()
            for (c in d.cargos) {
                val j = JSONObject()
                j.put("id", c.id); j.put("concepto", c.concepto); j.put("monto", c.monto); j.put("fecha", c.fecha); j.put("movId", c.movId); j.put("grupo", c.grupo)
                cs.put(j)
            }
            val ab = JSONArray()
            for (a in d.abonos) {
                val j = JSONObject()
                j.put("id", a.id); j.put("monto", a.monto); j.put("fecha", a.fecha); j.put("movId", a.movId)
                ab.put(j)
            }
            o.put("cargos", cs); o.put("abonos", ab)
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    private fun reemplazar(ctx: Context, d: Deudor) =
        guardar(ctx, lista(ctx).map { if (it.id == d.id) d else it })

    fun buscar(ctx: Context, id: Long) = lista(ctx).firstOrNull { it.id == id }

    fun nombres(ctx: Context) = lista(ctx).map { it.nombre }

    /** Activos primero (más deuda arriba), archivados al final. */
    fun ordenados(ctx: Context) =
        lista(ctx).sortedWith(compareBy<Deudor> { it.archivado }.thenByDescending { it.pendiente })

    fun totalPendiente(ctx: Context) = lista(ctx).filter { !it.archivado }.sumOf { it.pendiente.coerceAtLeast(0.0) }

    private var contador = 0L
    private fun nuevoId(): Long { contador++; return System.currentTimeMillis() * 100 + (contador % 100) }

    /** Agrega un cargo a la persona (la crea si no existe; si estaba archivada, la reactiva). */
    fun agregarCargo(ctx: Context, nombre: String, concepto: String, monto: Double, fecha: Long, movId: Long, grupo: Long = 0) {
        val l = lista(ctx).toMutableList()
        val i = l.indexOfFirst { it.nombre.trim().equals(nombre.trim(), ignoreCase = true) }
        val cargo = Cargo(nuevoId(), concepto, monto, fecha, movId, grupo)
        if (i >= 0) l[i] = l[i].copy(archivado = false, cargos = l[i].cargos + cargo)
        else l.add(Deudor(nuevoId(), nombre.trim(), false, listOf(cargo), emptyList()))
        guardar(ctx, l)
    }

    fun editarCargo(ctx: Context, deudorId: Long, cargo: Cargo) {
        val d = buscar(ctx, deudorId) ?: return
        val viejo = d.cargos.firstOrNull { it.id == cargo.id } ?: return
        reemplazar(ctx, d.copy(cargos = d.cargos.map { if (it.id == cargo.id) cargo else it }))
        // Si venía de una cuenta dividida, ajusta lo prestado
        if (cargo.movId != 0L && cargo.monto != viejo.monto) ajustarPrestamo(ctx, cargo.movId, cargo.monto - viejo.monto)
    }

    fun borrarCargo(ctx: Context, deudorId: Long, cargoId: Long) {
        val d = buscar(ctx, deudorId) ?: return
        val c = d.cargos.firstOrNull { it.id == cargoId } ?: return
        val nuevo = d.copy(cargos = d.cargos.filter { it.id != cargoId })
        if (nuevo.cargos.isEmpty() && nuevo.abonos.isEmpty()) guardar(ctx, lista(ctx).filter { it.id != d.id })
        else reemplazar(ctx, nuevo)
        if (c.movId != 0L) ajustarPrestamo(ctx, c.movId, -c.monto)
    }

    private fun ajustarPrestamo(ctx: Context, movId: Long, delta: Double) {
        val m = Store.all(ctx).firstOrNull { it.id == movId } ?: return
        val nuevo = m.monto + delta
        if (nuevo <= 0.005) Store.delete(ctx, movId) else Store.update(ctx, m.copy(monto = nuevo))
    }

    /** Registra un abono: crea el ingreso en la cuenta elegida y lo liga a la persona. */
    fun abonar(ctx: Context, deudorId: Long, monto: Double, fecha: Long, cuentaId: String) {
        val d = buscar(ctx, deudorId) ?: return
        val movId = System.currentTimeMillis()
        Store.add(ctx, Movimiento(movId, "ingreso", monto, "", "Abono de ${d.nombre}", fecha, cuentaId))
        reemplazar(ctx, d.copy(abonos = d.abonos + Abono(nuevoId(), monto, fecha, movId)))
    }

    fun borrarAbono(ctx: Context, deudorId: Long, abonoId: Long) {
        val d = buscar(ctx, deudorId) ?: return
        val a = d.abonos.firstOrNull { it.id == abonoId } ?: return
        reemplazar(ctx, d.copy(abonos = d.abonos.filter { it.id != abonoId }))
        if (a.movId != 0L) Store.delete(ctx, a.movId)
    }

    fun archivar(ctx: Context, deudorId: Long, archivado: Boolean) {
        val d = buscar(ctx, deudorId) ?: return
        reemplazar(ctx, d.copy(archivado = archivado))
    }

    fun renombrar(ctx: Context, deudorId: Long, nombre: String) {
        val d = buscar(ctx, deudorId) ?: return
        reemplazar(ctx, d.copy(nombre = nombre.trim()))
    }

    fun borrarDeudor(ctx: Context, deudorId: Long) {
        val d = buscar(ctx, deudorId) ?: return
        guardar(ctx, lista(ctx).filter { it.id != deudorId })
        for (c in d.cargos) if (c.movId != 0L) ajustarPrestamo(ctx, c.movId, -c.monto)
    }

    /** Si se borra el préstamo (la cuenta dividida) desde Movimientos, quita sus cargos. */
    fun quitarCargosDeMovimiento(ctx: Context, movId: Long) {
        val l = lista(ctx).mapNotNull { d ->
            val cs = d.cargos.filter { it.movId != movId }
            if (cs.isEmpty() && d.abonos.isEmpty()) null else d.copy(cargos = cs)
        }
        guardar(ctx, l)
    }

    fun personasDeMovimiento(ctx: Context, movId: Long): List<Pair<String, Double>> =
        lista(ctx).flatMap { d -> d.cargos.filter { it.movId == movId }.map { Pair(d.nombre, it.monto) } }

    /** Todas las personas de un cobro a varios, con lo que le toca a cada una. */
    fun personasDeGrupo(ctx: Context, grupo: Long): List<Pair<String, Cargo>> =
        lista(ctx).flatMap { d -> d.cargos.filter { it.grupo == grupo }.map { Pair(d.nombre, it) } }

    /** Mensaje de un cobro a varios para mandar a todos a la vez. */
    fun mensajeGrupo(ctx: Context, grupo: Long): String? {
        val ps = personasDeGrupo(ctx, grupo)
        if (ps.isEmpty()) return null
        val df = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val c0 = ps[0].second
        val total = ps.sumOf { it.second.monto }
        val iguales = ps.size > 1 && ps.all { kotlin.math.abs(it.second.monto - c0.monto) < 0.015 }
        val sb = StringBuilder()
        sb.append("🧾 *Cobro: ${c0.concepto.ifBlank { "Sin descripción" }}*\n")
        sb.append("📅 ${df.format(Date(c0.fecha))}\n")
        sb.append("👥 *${ps.size} personas* · Total *${Fmt.money(total)}*\n\n")
        sb.append("*Lo que le toca a cada quien:*\n")
        for ((n, c) in ps) sb.append("• $n: *${Fmt.money(c.monto)}*\n")
        sb.append("\n")
        if (iguales) sb.append("_Mismo monto para todos: ${Fmt.money(c0.monto)}._\n")
        sb.append("✅ Suma de todas las partes: ${Fmt.money(total)}.\n")
        sb.append("\n¡Gracias! 🙌")
        return sb.toString()
    }

    /** Mensaje para WhatsApp (los *asteriscos* salen en negritas). */
    fun mensaje(d: Deudor): String {
        val df = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val sb = StringBuilder()
        sb.append("Hola *${d.nombre}* 👋\n")
        sb.append("Te comparto el detalle de lo pendiente:\n\n")
        sb.append("*Detalle*\n")
        for (c in d.cargos.sortedBy { it.fecha }) {
            val concepto = c.concepto.ifBlank { "Sin descripción" }
            sb.append("• ${df.format(Date(c.fecha))} · $concepto — ${Fmt.money(c.monto)}\n")
        }
        if (d.abonos.isNotEmpty()) {
            sb.append("\n*Abonos recibidos*\n")
            for (a in d.abonos.sortedBy { it.fecha }) {
                sb.append("• ${df.format(Date(a.fecha))} — ${Fmt.money(a.monto)}\n")
            }
            sb.append("\nTotal: ${Fmt.money(d.total)}\n")
            sb.append("Abonado: ${Fmt.money(d.abonado)}\n")
        }
        val p = d.pendiente
        sb.append("\n")
        if (p <= 0.005) sb.append("*✅ Todo pagado. ¡Gracias!*")
        else sb.append("*💰 Total pendiente: ${Fmt.money(p)}*")
        return sb.toString()
    }
}
