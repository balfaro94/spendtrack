package com.boris.gastos

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Activación por teléfono: la app muestra un código del equipo y solo funciona con el
 * código de activación que genera el administrador para ese equipo.
 */
object Licencia {
    /** Viene del secreto MISGASTOS_SECRETO de GitHub al compilar; nunca está en el código. Vacío = sin activación. */
    private val SECRETO: String = BuildConfig.SECRETO
    const val WHATSAPP = "50377797532"
    private const val PREFS = "licencia"   // separado de los datos: el respaldo no lo copia a otro teléfono
    private const val ALF = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun formato(bytes: ByteArray): String {
        val sb = StringBuilder()
        for (i in 0 until 8) sb.append(ALF[(bytes[i].toInt() and 0xFF) % ALF.length])
        return sb.substring(0, 4) + "-" + sb.substring(4, 8)
    }

    fun limpiar(c: String) = c.uppercase().filter { it in ALF }

    /** Saca el código XXXX-XXXX de un texto pegado (aunque venga con más palabras). */
    fun extraerCodigo(texto: String): String? {
        val t = texto.uppercase()
        val m = Regex("([$ALF]{4})[- ]?([$ALF]{4})(?![$ALF])").findAll(t).lastOrNull() ?: return null
        return m.groupValues[1] + "-" + m.groupValues[2]
    }

    @SuppressLint("HardwareIds")
    fun codigoEquipo(ctx: Context): String {
        val id = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID) ?: "sin-id"
        return formato(MessageDigest.getInstance("SHA-256").digest(("equipo:" + id).toByteArray()))
    }

    fun codigoActivacion(codigoEquipo: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(SECRETO.toByteArray(), "HmacSHA256"))
        return formato(mac.doFinal(limpiar(codigoEquipo).toByteArray()))
    }

    fun activada(ctx: Context): Boolean {
        if (SECRETO.isEmpty()) return true
        val guardado = prefs(ctx).getString("activacion", null) ?: return false
        return limpiar(guardado) == limpiar(codigoActivacion(codigoEquipo(ctx)))
    }

    fun activar(ctx: Context, codigo: String): Boolean {
        val ok = limpiar(codigo) == limpiar(codigoActivacion(codigoEquipo(ctx)))
        if (ok) prefs(ctx).edit().putString("activacion", codigo).apply()
        return ok
    }

    fun esAdmin(ctx: Context) = prefs(ctx).getBoolean("admin", false)

    /** La clave maestra es el mismo secreto: activa este teléfono y habilita el generador de códigos. */
    fun desbloquearAdmin(ctx: Context, clave: String): Boolean {
        if (SECRETO.isEmpty() || clave.trim() != SECRETO) return false
        prefs(ctx).edit().putBoolean("admin", true)
            .putString("activacion", codigoActivacion(codigoEquipo(ctx))).apply()
        return true
    }
}
