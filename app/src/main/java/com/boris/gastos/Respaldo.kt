package com.boris.gastos

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Respaldo de todos los datos de la app en un archivo .json en el teléfono. */
object Respaldo {
    private const val PREFS = "gastos"
    private const val CONF = "respaldo_conf"     // configuración del respaldo (no se respalda a sí misma)
    private const val K_CARPETA = "carpeta"
    private const val K_ULTIMO = "ultimo"
    private const val K_ARCHIVO = "archivo"
    const val NOMBRE_AUTO = "MisGastos-respaldo-automatico.json"

    fun nombreManual(): String =
        "MisGastos-respaldo-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".json"

    /** Todo el contenido de la app como texto JSON. */
    fun generar(ctx: Context): String {
        val datos = JSONObject()
        for ((k, v) in ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all) {
            if (k.startsWith("w_pagina_")) continue
            val o = JSONObject()
            when (v) {
                is String -> { o.put("t", "s"); o.put("v", v) }
                is Boolean -> { o.put("t", "b"); o.put("v", v) }
                is Int -> { o.put("t", "i"); o.put("v", v) }
                is Long -> { o.put("t", "l"); o.put("v", v) }
                is Float -> { o.put("t", "f"); o.put("v", v.toDouble()) }
                is Set<*> -> { o.put("t", "ss"); o.put("v", org.json.JSONArray(v.map { it.toString() })) }
                else -> continue
            }
            datos.put(k, o)
        }
        val r = JSONObject()
        r.put("app", "MisGastos")
        r.put("version", 1)
        r.put("fecha", System.currentTimeMillis())
        r.put("datos", datos)
        return r.toString(2)
    }

    /** Reemplaza todos los datos por los del respaldo. Devuelve un mensaje de error o null si salió bien. */
    fun restaurar(ctx: Context, texto: String): String? {
        val r = try { JSONObject(texto) } catch (e: Exception) { return "El archivo no es un respaldo válido." }
        if (r.optString("app") != "MisGastos") return "Ese archivo no es un respaldo de Mis Gastos."
        val datos = r.optJSONObject("datos") ?: return "El respaldo está vacío."
        val e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        e.clear()
        val it = datos.keys()
        while (it.hasNext()) {
            val k = it.next()
            val o = datos.getJSONObject(k)
            when (o.optString("t")) {
                "s" -> e.putString(k, o.getString("v"))
                "b" -> e.putBoolean(k, o.getBoolean("v"))
                "i" -> e.putInt(k, o.getInt("v"))
                "l" -> e.putLong(k, o.getLong("v"))
                "f" -> e.putFloat(k, o.getDouble("v").toFloat())
                "ss" -> { val a = o.getJSONArray("v"); e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        e.commit()
        GastosWidget.refresh(ctx)
        PagosAuto.programar(ctx)
        return null
    }

    fun escribir(ctx: Context, uri: Uri, texto: String): Boolean = try {
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(texto.toByteArray()) }
        true
    } catch (e: Exception) { false }

    fun leer(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (e: Exception) { null }

    // ---------- respaldo automático en una carpeta elegida ----------

    private fun conf(ctx: Context) = ctx.getSharedPreferences(CONF, Context.MODE_PRIVATE)

    fun carpeta(ctx: Context): Uri? = conf(ctx).getString(K_CARPETA, null)?.let { Uri.parse(it) }

    fun ultimo(ctx: Context): Long = conf(ctx).getLong(K_ULTIMO, 0)

    fun activarAuto(ctx: Context, carpeta: Uri) {
        conf(ctx).edit().putString(K_CARPETA, carpeta.toString()).remove(K_ARCHIVO).apply()
        auto(ctx)
    }

    fun desactivarAuto(ctx: Context) {
        val u = carpeta(ctx)
        if (u != null) try {
            ctx.contentResolver.releasePersistableUriPermission(
                u, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (_: Exception) {}
        conf(ctx).edit().clear().apply()
    }

    /** Guarda (o sobrescribe) el respaldo automático en la carpeta elegida. */
    fun auto(ctx: Context): Boolean {
        val arbol = carpeta(ctx) ?: return false
        return try {
            val c = conf(ctx)
            var archivo = c.getString(K_ARCHIVO, null)?.let { Uri.parse(it) }
            var ok = archivo != null && escribir(ctx, archivo, generar(ctx))
            if (!ok) {
                val padre = DocumentsContract.buildDocumentUriUsingTree(arbol, DocumentsContract.getTreeDocumentId(arbol))
                archivo = DocumentsContract.createDocument(ctx.contentResolver, padre, "application/json", NOMBRE_AUTO)
                ok = archivo != null && escribir(ctx, archivo, generar(ctx))
                if (ok) c.edit().putString(K_ARCHIVO, archivo.toString()).apply()
            }
            if (ok) c.edit().putLong(K_ULTIMO, System.currentTimeMillis()).apply()
            ok
        } catch (e: Exception) { false }
    }
}
