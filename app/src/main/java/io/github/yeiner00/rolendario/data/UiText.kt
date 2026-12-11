package io.github.yeiner00.rolendario.data

import android.content.res.Resources
import androidx.annotation.StringRes

/**
 * Un texto para la persona, sin resolver: el recurso y sus argumentos. Las validaciones lo
 * devuelven así para que la interfaz lo muestre en el idioma del teléfono.
 */
data class UiText(@StringRes val id: Int, val args: List<Any> = emptyList()) {
    constructor(@StringRes id: Int, vararg args: Any) : this(id, args.toList())

    fun resolve(resources: Resources): String = resources.getString(id, *args.toTypedArray())
}

/** Un dato que no se puede guardar, con el motivo para mostrar. */
class UserMessageException(val text: UiText) : IllegalArgumentException("UiText(${text.id})")

/** Como [require], pero con un motivo que la interfaz puede mostrar traducido. */
internal inline fun requireUser(condition: Boolean, text: () -> UiText) {
    if (!condition) throw UserMessageException(text())
}
