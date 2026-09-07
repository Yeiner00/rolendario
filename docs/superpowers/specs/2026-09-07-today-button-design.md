# Botón "Hoy" — Design Spec

Fecha: 2026-09-07 | Estado: aprobado por el usuario | App: Rolendario (Android, Compose, `main`)

## Objetivo

Permitir volver rápido al día de hoy cuando el usuario navegó a otro mes, como hacen todos los calendarios. Alcance: solo MainScreen, sin cambios de navegación, temas ni persistencia.

## Decisiones del usuario

- Ubicación: chip "Hoy" en el TopAppBar, junto al título del mes (opción A de 3 mockups).
- Visibilidad: solo aparece cuando `currentMonth != YearMonth.now()` (fuera del mes actual).
- Al tocar: salta al mes actual Y selecciona hoy (abre su detalle).

## UI — `app/.../ui/screens/MainScreen.kt` (TopAppBar, ~líneas 112-161)

- Chip compacto estilo `AssistChip`/`TextButton` junto al título del mes.
- `testTag("today_button")`, `contentDescription = "Volver al día de hoy"`, `Role.Button`.
- Envoltorio `AnimatedVisibility` con fade (coherente con el resto de la pantalla).
- Condición de visibilidad: `currentMonth != YearMonth.now()` (`currentMonth` ya es `YearMonth` en el ViewModel; comparar en el composable, sin estado nuevo).
- onClick: `viewModel.goToToday()` + `isDayPanelVisible = true` (reabre el panel si estaba colapsado, porque seleccionar hoy implica ver su detalle).

## Lógica — `app/.../ui/viewmodel/MainViewModel.kt`

- Nueva función:
  ```kotlin
  fun goToToday() {
      _currentMonth.value = YearMonth.now()
      _selectedDate.value = LocalDate.now()
  }
  ```
- Atómica: una sola pasada de recomposición (vs. dos llamadas desde la UI).
- Sin persistencia ni sync nuevos: el sync mensual existente reacciona al cambio de `currentMonth`; `selectedDate` no se persiste hoy y no se cambia eso.

## Casos borde

- Ya estás en el mes actual: el chip no se muestra (no hay estado "atenuado").
- Panel del día colapsado: se reabre al tocar (ver UI).
- Cambio de mes a medianoche con la app abierta: el chip aparece/desaparece solo si `currentMonth` deja de coincidir; no se agrega reloj en vivo (fuera de alcance).

## Testing

- Unit test `goToToday()`: partiendo de otro mes y otra fecha, verifica `currentMonth == YearMonth.now()` y `selectedDate == LocalDate.now()`.
- Verificación estándar: `:app:testDebugUnitTest` + `:app:assembleDebug` en verde.

## Fuera de alcance (YAGNI)

- Reloj en vivo / actualización a medianoche, gesto swipe dedicado, atajo de teclado, cambios en Vacations/Settings, Navigation, temas, `WindowSizeClass`.
