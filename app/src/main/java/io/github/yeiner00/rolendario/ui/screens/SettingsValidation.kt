package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.ShiftConfigRules

internal fun validateDayCount(input: String, fieldName: String): String? {
    val min = ShiftConfigRules.MIN_DAYS
    val max = ShiftConfigRules.MAX_DAYS
    val value = input.trim().toIntOrNull() ?: return "$fieldName debe ser un número entre $min y $max"
    return if (value in ShiftConfigRules.dayRange) null else "$fieldName debe estar entre $min y $max"
}

internal fun validateReferenceDate(input: String): String? =
    if (ShiftConfigRules.parseReferenceDate(input) != null) null else "Fecha inválida (usa el selector de fecha)"
