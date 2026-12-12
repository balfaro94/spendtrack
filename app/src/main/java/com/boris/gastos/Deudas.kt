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
data class Abono(val id: Long, val monto: Double, val fecha: Long, val movId: Long, val cargoId: Long = 0)

/** Un cobro (una TV, una cena, una rifa…) con todas sus personas. */
class Cobro(
    val clave: String,
    val concepto: String,
    val fecha: Long,
    val grupo: Long,
    val movId: Long,
    val partes: List<Pair<Deudor, Cargo>>,
    val pagado: Map<Long, Double>     // cargoId → lo que ya pagó esa persona de este cobro
) {
    val total: Double get() = partes.sumOf { it.second.monto }
    val cobrado: Double get() = partes.sumOf { (pagado[it.second.id] ?: 0.0).coerceAtMost(it.second.monto) }
    val resta: Double get() = (total - cobrado).coerceAtLeast(0.0)
    fun restaDe(c: Cargo) = (c.monto - (pagado[c.id] ?: 0.0)).coerceAtLeast(0.0)
}

data class Deudor(
    val id: Long,
    val nombre: String,
    val archivado: Boolean,
    val cargos: List<Cargo>,
    val abonos: List<Abono>,
    val telefono: String = ""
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
                Abono(a.getLong("id"), a.getDouble("monto"), a.getLong("fecha"), a.optLong("movId", 0), a.optLong("cargoId", 0))
            }
            out.add(Deudor(o.getLong("id"), o.getString("nombre"), o.optBoolean("archivado", false), cargos, abonos, o.optString("telefono", "")))
        }
        return out
    }

    private fun guardar(ctx: Context, l: List<Deudor>) {
        val arr = JSONArray()
        for (d in l) {
            val o = JSONObject()
            o.put("id", d.id); o.put("nombre", d.nombre); o.put("archivado", d.archivado); o.put("telefono", d.telefono)
            val cs = JSONArray()
            for (c in d.cargos) {
                val j = JSONObject()
                j.put("id", c.id); j.put("concepto", c.concepto); j.put("monto", c.monto); j.put("fecha", c.fecha); j.put("movId", c.movId); j.put("grupo", c.grupo)
                cs.put(j)
            }
            val ab = JSONArray()
            for (a in d.abonos) {
                val j = JSONObject()
                j.put("id", a.id); j.put("monto", a.monto); j.put("fecha", a.fecha); j.put("movId", a.movId); j.put("cargoId", a.cargoId)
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
    fun abonar(ctx: Context, deudorId: Long, monto: Double, fecha: Long, cuentaId: String, cargoId: Long = 0) {
        val d = buscar(ctx, deudorId) ?: return
        val movId = System.currentTimeMillis()
        val concepto = d.cargos.firstOrNull { it.id == cargoId }?.concepto
        val nota = "Abono de ${d.nombre}" + if (!concepto.isNullOrBlank()) " · $concepto" else ""
        Store.add(ctx, Movimiento(movId, "ingreso", monto, "", nota, fecha, cuentaId))
        reemplazar(ctx, d.copy(abonos = d.abonos + Abono(nuevoId(), monto, fecha, movId, cargoId)))
    }

    /**
     * Cuánto se ha pagado de cada cargo de la persona. Los abonos hechos a un cobro específico
     * van a ese cargo; los abonos generales se reparten del cargo más viejo al más nuevo.
     */
    fun pagadoPorCargo(d: Deudor): Map<Long, Double> {
        val pagado = HashMap<Long, Double>()
        val ids = d.cargos.map { it.id }.toSet()
        var libre = 0.0
        for (a in d.abonos) {
            if (a.cargoId != 0L && a.cargoId in ids) pagado[a.cargoId] = (pagado[a.cargoId] ?: 0.0) + a.monto
            else libre += a.monto
        }
        // lo que sobre de un cargo pagado de más también queda libre
        for (c in d.cargos) {
            val p = pagado[c.id] ?: 0.0
            if (p > c.monto) { libre += p - c.monto; pagado[c.id] = c.monto }
        }
        for (c in d.cargos.sortedBy { it.fecha }) {
            if (libre <= 0.005) break
            val falta = c.monto - (pagado[c.id] ?: 0.0)
            if (falta > 0) {
                val usar = minOf(falta, libre)
                pagado[c.id] = (pagado[c.id] ?: 0.0) + usar
                libre -= usar
            }
        }
        return pagado
    }

    /** Agrupa los cargos por cobro: cobro a varios (grupo), cuenta dividida (préstamo) o deuda suelta. */
    fun cobros(ctx: Context): List<Cobro> {
        val todos = lista(ctx)
        val pagados = HashMap<Long, Double>()
        for (d in todos) pagados.putAll(pagadoPorCargo(d))
        val grupos = LinkedHashMap<String, MutableList<Pair<Deudor, Cargo>>>()
        for (d in todos) for (c in d.cargos) {
            val clave = when {
                c.grupo != 0L -> "g${c.grupo}"
                c.movId != 0L -> "m${c.movId}"
                else -> "c${c.id}"
            }
            grupos.getOrPut(clave) { mutableListOf() }.add(Pair(d, c))
        }
        return grupos.map { (k, ps) ->
            val c0 = ps.minByOrNull { it.second.fecha }!!.second
            Cobro(k, c0.concepto, c0.fecha, c0.grupo, c0.movId, ps, pagados)
        }.sortedByDescending { it.fecha }
    }

    /**
     * Borra un cobro hecho por error: quita sus cargos y los abonos ligados a ellos.
     * No toca tus movimientos: no se quita ni se pone dinero en tu disponible.
     */
    fun borrarCobro(ctx: Context, c: Cobro) {
        val ids = c.partes.map { it.second.id }.toSet()
        val l = lista(ctx).mapNotNull { d ->
            val cs = d.cargos.filter { it.id !in ids }
            val ab = d.abonos.filter { it.cargoId == 0L || it.cargoId !in ids }
            if (cs.isEmpty() && ab.isEmpty()) null else d.copy(cargos = cs, abonos = ab)
        }
        guardar(ctx, l)
        archivarCobro(ctx, c.clave, false)
    }

    /** Cambia el nombre de un cobro completo (todas sus personas). */
    fun renombrarCobro(ctx: Context, c: Cobro, nuevo: String) {
        val ids = c.partes.map { it.second.id }.toSet()
        guardar(ctx, lista(ctx).map { d -> d.copy(cargos = d.cargos.map { if (it.id in ids) it.copy(concepto = nuevo) else it }) })
        if (c.movId != 0L) {
            val m = Store.all(ctx).firstOrNull { it.id == c.movId }
            if (m != null) Store.update(ctx, m.copy(nota = nuevo))
        }
    }

    private fun archivadosPrefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun cobroArchivado(ctx: Context, clave: String) =
        archivadosPrefs(ctx).getStringSet("cobrosArchivados", emptySet())?.contains(clave) == true

    fun archivarCobro(ctx: Context, clave: String, archivar: Boolean) {
        val set = HashSet(archivadosPrefs(ctx).getStringSet("cobrosArchivados", emptySet()) ?: emptySet())
        if (archivar) set.add(clave) else set.remove(clave)
        archivadosPrefs(ctx).edit().putStringSet("cobrosArchivados", set).apply()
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

    fun asignarTelefono(ctx: Context, deudorId: Long, tel: String) {
        val d = buscar(ctx, deudorId) ?: return
        reemplazar(ctx, d.copy(telefono = tel.trim()))
    }

    /** Número listo para WhatsApp: solo dígitos y con 503 si es un número local de 8 dígitos. */
    fun numeroWhatsApp(tel: String): String? {
        val dig = tel.filter { it.isDigit() }
        return when {
            dig.isEmpty() -> null
            dig.length == 8 -> "503$dig"
            else -> dig
        }
    }

    /** Personas que todavía deben algo (sin archivar). */
    fun pendientes(ctx: Context) = lista(ctx).filter { !it.archivado && it.pendiente > 0.005 }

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
