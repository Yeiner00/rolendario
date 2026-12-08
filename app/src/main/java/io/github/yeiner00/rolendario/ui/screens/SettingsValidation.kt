package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.ShiftConfigRules

internal fun validateReferenceDate(input: String): String? =
    if (ShiftConfigRules.parseReferenceDate(input) != null) null else "Fecha inválida (usa el selector de fecha)"
