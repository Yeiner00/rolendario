package io.github.yeiner00.rolendario.ui.anim

import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import io.github.yeiner00.rolendario.R

/** Se llama dentro del contenido del diálogo, donde LocalView pertenece a su ventana. */
@Composable
internal fun DialogFade() {
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()
    SideEffect {
        var parent = view.parent
        while (parent != null && parent !is DialogWindowProvider) {
            parent = parent.parent
        }
        (parent as? DialogWindowProvider)?.window?.applyDialogFade(reducedMotion)
    }
}

/** Mismo efecto para ventanas Compose y selectores nativos de fecha/hora. */
internal fun Window.applyDialogFade(reducedMotion: Boolean) {
    val animations = if (reducedMotion) 0 else R.style.DialogFadeAnimation
    if (attributes.windowAnimations != animations) {
        // Android conserva la salida incluso cuando Compose ya retiró el diálogo.
        setWindowAnimations(animations)
    }
}
