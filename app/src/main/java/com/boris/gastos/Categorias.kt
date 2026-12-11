package com.boris.gastos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Categoria(val nombre: String, val color: Int, val notaObligatoria: Boolean, val meta: Double = 0.0, val enWidget: Boolean = false, val palabras: String = "")

/** Categorías definidas por el usuario, guardadas en el teléfono. */
object Categorias {
    private const val PREFS = "gastos"
    private const val KEY = "categorias"

    val PALETA = listOf(
        0xFFFF7043.toInt(), 0xFFEC407A.toInt(), 0xFF42A5F5.toInt(), 0xFFFFCA28.toInt(),
        0xFF66BB6A.toInt(), 0xFFE53935.toInt(), 0xFFAB47BC.toInt(), 0xFF26C6DA.toInt(),
        0xFF8D6E63.toInt(), 0xFFD4E157.toInt(), 0xFF5C6BC0.toInt(), 0xFF78909C.toInt()
    )

    /** Para quien instala la app por primera vez. */
    private val PREDETERMINADAS = listOf(
        Categoria("Comida", PALETA[0], false),
        Categoria("Transporte", PALETA[2], false),
        Categoria("Servicios", PALETA[3], false),
        Categoria("Supermercado", PALETA[4], false),
        Categoria("Salud", PALETA[5], false),
        Categoria("Entretenimiento", PALETA[6], false),
        Categoria("Otros", PALETA[11], true)
    )

    /** Las que ya existían en versiones anteriores (para no perder lo registrado). */
    private val ANTERIORES = listOf(
        Categoria("Comida yo", PALETA[0], false),
        Categoria("Dates", PALETA[1], false),
        Categoria("Transporte", PALETA[2], false),
        Categoria("Servicios", PALETA[3], false),
        Categoria("Supermercado", PALETA[4], false),
        Categoria("Yessi ❤️", PALETA[5], false),
        Categoria("Otros", PALETA[11], true)
    )

    private val RENOMBRES = mapOf(
        "Comida in couple / Dates" to "Dates",
        "For Yessi <3" to "Yessi ❤️",
        "Gym" to "Otros"
    )

    fun lista(ctx: Context): List<Categoria> {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val s = prefs.getString(KEY, null) ?: return inicializar(ctx)
        val arr = JSONArray(s)
        val out = mutableListOf<Categoria>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Categoria(o.getString("nombre"), o.getInt("color"), o.optBoolean("notaObligatoria", false), o.optDouble("meta", 0.0), o.optBoolean("enWidget", false), o.optString("palabras", "")))
        }
        return out
    }

    fun nombres(ctx: Context) = lista(ctx).map { it.nombre }

    fun guardar(ctx: Context, l: List<Categoria>) {
        val arr = JSONArray()
        for (c in l) {
            val o = JSONObject()
            o.put("nombre", c.nombre); o.put("color", c.color); o.put("notaObligatoria", c.notaObligatoria); o.put("meta", c.meta); o.put("enWidget", c.enWidget); o.put("palabras", c.palabras)
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        MetasWidget.refresh(ctx)
    }

    /** Categorías que salen en el widget de metas: las marcadas (o las primeras con meta), máximo 4. */
    fun paraWidget(ctx: Context): List<Categoria> {
        val conMeta = lista(ctx).filter { it.meta > 0 }
        val marcadas = conMeta.filter { it.enWidget }
        return (if (marcadas.isNotEmpty()) marcadas else conMeta).take(4)
    }

    /** Primera vez: si ya hay datos de versiones viejas los conserva, si no usa las genéricas. */
    private fun inicializar(ctx: Context): List<Categoria> {
        val movs = Store.all(ctx)
        val l = if (movs.isNotEmpty()) {
            val migrados = movs.map { m ->
                val nuevo = RENOMBRES[m.categoria]
                if (m.tipo != "gasto" || nuevo == null) m
                else m.copy(categoria = nuevo, nota = if (m.categoria == "Gym" && m.nota.isEmpty()) "Gym" else m.nota)
            }
            Store.save(ctx, migrados)
            ANTERIORES
        } else PREDETERMINADAS
        guardar(ctx, l)
        return l
    }

    fun buscar(ctx: Context, nombre: String) = lista(ctx).firstOrNull { it.nombre == nombre }

    fun color(ctx: Context, nombre: String): Int = buscar(ctx, nombre)?.color ?: 0xFF9E9E9E.toInt()

    /** Agrega o reemplaza. Si cambia el nombre, actualiza los gastos ya registrados. */
    fun guardarUna(ctx: Context, original: String?, c: Categoria) {
        val l = lista(ctx).toMutableList()
        val i = if (original == null) -1 else l.indexOfFirst { it.nombre == original }
        if (i >= 0) l[i] = c else l.add(c)
        guardar(ctx, l)
        if (original != null && original != c.nombre) Store.moverCategoria(ctx, original, c.nombre)
    }

    fun borrar(ctx: Context, nombre: String, moverA: String?) {
        if (moverA != null) Store.moverCategoria(ctx, nombre, moverA)
        guardar(ctx, lista(ctx).filter { it.nombre != nombre })
    }

    fun mover(ctx: Context, nombre: String, delta: Int) {
        val l = lista(ctx).toMutableList()
        val i = l.indexOfFirst { it.nombre == nombre }
        val j = i + delta
        if (i < 0 || j < 0 || j >= l.size) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        guardar(ctx, l)
    }
}
