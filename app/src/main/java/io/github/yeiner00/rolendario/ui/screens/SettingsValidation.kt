package io.github.yeiner00.rolendario.ui.screens

import androidx.annotation.StringRes
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.ShiftConfigRules

/** null si la fecha vale; si no, el motivo para mostrar. */
@StringRes
internal fun validateReferenceDate(input: String): Int? =
    if (ShiftConfigRules.parseReferenceDate(input) != null) null else R.string.invalid_date
