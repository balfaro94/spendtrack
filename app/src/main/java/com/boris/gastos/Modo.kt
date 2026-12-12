package com.boris.gastos

import android.content.Context

/**
 * Modo práctica: los mismos datos de la app pero guardados aparte, para practicar o simular
 * sin tocar la cuenta real. Siempre arranca en Real.
 */
object Modo {
    private const val REAL = "gastos"
    private const val PRACTICA = "gastos_practica"
    private val CLAVES = listOf("movimientos", "categorias", "fuentes", "deudores", "pagosAuto", "cuentasAmigos", "cobrosArchivados")

    @Volatile var practica = false

    fun datos(ctx: Context) = ctx.getSharedPreferences(if (practica) PRACTICA else REAL, Context.MODE_PRIVATE)

    /** Widgets, notificaciones y avisos siempre usan la cuenta real. */
    inline fun <T> enReal(bloque: () -> T): T {
        val antes = practica
        practica = false
        try { return bloque() } finally { practica = antes }
    }

    fun practicaVacia(ctx: Context) =
        ctx.getSharedPreferences(PRACTICA, Context.MODE_PRIVATE).all.keys.none { it in CLAVES }

    fun reiniciarPractica(ctx: Context) {
        ctx.getSharedPreferences(PRACTICA, Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Copia tus datos reales a la práctica para simular. */
    fun copiarReal(ctx: Context) {
        val real = ctx.getSharedPreferences(REAL, Context.MODE_PRIVATE)
        val e = ctx.getSharedPreferences(PRACTICA, Context.MODE_PRIVATE).edit().clear()
        for (k in CLAVES) {
            when (val v = real.all[k]) {
                is String -> e.putString(k, v)
                is Set<*> -> e.putStringSet(k, v.map { it.toString() }.toSet())
            }
        }
        e.commit()
    }

    /** Datos de ejemplo para practicar. Llamar ya en modo práctica. */
    fun cargarEjemplo(ctx: Context) {
        reiniciarPractica(ctx)
        val ahora = System.currentTimeMillis()
        val dia = 24L * 60 * 60 * 1000
        Categorias.lista(ctx)   // crea las categorías genéricas
        Fuentes.guardarUna(ctx, Fuente("demo_visa", "Visa", "Banco Ejemplo", Fuentes.CREDITO, Categorias.PALETA[2], 500.0, "visa"))
        val cats = Categorias.nombres(ctx)
        fun cat(i: Int) = cats.getOrElse(i) { cats.firstOrNull() ?: "" }
        Store.add(ctx, Movimiento(ahora - 6 * dia, "ingreso", 1000.0, "", "Salario (ejemplo)", ahora - 6 * dia, Fuentes.EFECTIVO))
        Store.add(ctx, Movimiento(ahora - 5 * dia, "gasto", 12.50, cat(0), "Almuerzo", ahora - 5 * dia, Fuentes.EFECTIVO))
        Store.add(ctx, Movimiento(ahora - 4 * dia, "gasto", 8.0, cat(1), "Bus y Uber", ahora - 4 * dia, Fuentes.EFECTIVO))
        Store.add(ctx, Movimiento(ahora - 3 * dia, "gasto", 65.0, cat(3), "Súper de la semana", ahora - 3 * dia, "demo_visa"))
        Store.add(ctx, Movimiento(ahora - 2 * dia, "gasto", 35.0, cat(2), "Internet", ahora - 2 * dia, Fuentes.EFECTIVO))
        Store.add(ctx, Movimiento(ahora - dia, "pago", 50.0, "", "Pago a la Visa", ahora - dia, Fuentes.EFECTIVO, "demo_visa"))
        Deudas.agregarCargo(ctx, "Ana (ejemplo)", "Cena", 15.0, ahora - dia, 0)
    }
}
