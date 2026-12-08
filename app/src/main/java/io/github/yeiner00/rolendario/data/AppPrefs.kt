package io.github.yeiner00.rolendario.data

/** Archivo de preferencias de la app, compartido por la interfaz y la base de datos. */
object AppPrefs {
    const val NAME = "rolendario_prefs"

    /**
     * Horario de las guardias nuevas antes del catálogo de marcas (base versión 5). La migración
     * a la versión 6 los copia una sola vez a las marcas "DAY" y "NIGHT"; después no se leen.
     */
    const val LEGACY_GUARD_DAY_HOURS = "guard_day_hours"
    const val LEGACY_GUARD_NIGHT_HOURS = "guard_night_hours"
}
