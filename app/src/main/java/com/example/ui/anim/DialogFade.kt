package com.example.ui.anim

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.example.R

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
        val window = (parent as? DialogWindowProvider)?.window
        val animations = if (reducedMotion) 0 else R.style.DialogFadeAnimation
        if (window != null && window.attributes.windowAnimations != animations) {
            // Android conserva la salida incluso cuando Compose ya retiró el diálogo.
            window.setWindowAnimations(animations)
        }
    }
}
