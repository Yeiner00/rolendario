# Diseño: cabecera estática mes / año + botón hoy siempre visible (opción B)

Fecha: 2026-09-08
Estado: aprobado por usuario (opción B mínima)
Alcance: `app/src/main/java/com/example/ui/screens/MainScreen.kt` topBar (líneas 147-214 aprox.)

## Contexto

Al mover horizontalmente entre meses (pager), la parte superior baila:
- Hoy el título es un solo `Text("${mes} ${año}")` (`MainScreen.kt:165-166`), el ancho cambia con el largo del mes ("Mayo" vs "Septiembre") y el año se acerca/aleja.
- El botón hoy solo existe con `if (currentMonth != YearMonth.now())` (`MainScreen.kt:178`), aparece/desaparece y reacomoda el layout.

Objetivo: espacios reservados fijos para mes y año, año quieto, botón hoy siempre en su sitio gris-desactivado en mes actual y vivo en otros meses.

## Decisión (opción B)

Mínimo estático con un solo diálogo. Se descartó partir en 2 diálogos (opción A) y medición en runtime (opción C) por alcance.

## Componentes

TopAppBar title = `Row(verticalAlignment=Center)` con:

1. Selector (un solo clicable):
   - `Row(clip(RoundedCornerShape(8.dp)), clickable(role=Button, onClickLabel="Cambiar mes y año") { showMonthSelectorDialog = true }, semantics { contentDescription = "Seleccionar mes y año actual" })`
   - Dentro: `Box(Modifier.widthIn(min = AnchoMesFijo))` con `Text(mes)` (`TextStyle.FULL`, `localeCR`, titlecase, `titleLarge Bold`, `maxLines=1`, `TextAlign.Start`), `Spacer(8.dp)` fijo, `Box(ancho AñoFijo)` con `Text(año)` (misma tipografía, `maxLines=1`), `Spacer(4.dp)`, `Icon(ArrowDropDown, tint=primary)`.
   - `AnchoMesFijo`: constante que cabe "Septiembre" (el más largo en es-CR) en `titleLarge Bold`. Nombres cortos ("Mayo") alineados a inicio, hueco sobra a la derecha. Criterio de aceptación: al alternar Mayo/Septiembre la posición X del año varía 0.dp. El valor exacto en dp lo fija el plan de implementación tras medir en preview.
   - `AñoFijo`: ancho 4 dígitos.
   - Sin `AnimatedContent`/fade en header (ya retirado por competir con swipe).

2. Botón hoy (siempre compuesto):
   - `Row { Spacer(4.dp); IconButton(onClick={ viewModel.goToToday(); isDayPanelVisible=true }, enabled = currentMonth != YearMonth.now(), modifier=testTag("today_button")) { Icon(Today, contentDescription="Volver al día de hoy") } }`
   - Sin `if` condicional. Tamaño constante 48.dp. Desactivado = gris estándar Material3 (`enabled=false`), sin alpha extra.
   - Fuera del área clicable del selector.

3. Actions sin cambios: `settings_button`.

## Flujo de datos

- `currentMonth: StateFlow<YearMonth>` -> deriva `mesNombre`, `añoTexto`, `isTodayMonth = currentMonth == YearMonth.now()`.
- Clic selector -> `showMonthSelectorDialog=true` -> `MonthYearSelectorDialog(initialMonth=currentMonth)` existente, sin cambios.
- Clic hoy (solo cuando `enabled`) -> `selectMonth(now)` + reapertura panel. Cuando desactivado no hay evento.

## Manejo de errores / bordes

- Locale es-CR fijo (`localeCR`), sin cambios.
- Rotación / tablet: bloques fijos no dependen de `BoxWithConstraints`, funcionan en phone y expanded-width.
- Accesibilidad: TalkBack anuncia selector igual que hoy; botón hoy anuncia desactivado en mes actual. Sin cambios de tags.
- Sin animación de layout: no usar `animateContentSize` en header para evitar pelear con pager.

## Pruebas

- Suite existente `:app:testDebugUnitTest` (38 pruebas) debe seguir verde. No renombrar tags (`today_button`, `month_pager`, `settings_button`).
- Verificación manual: swipe Ene -> Sep -> Mayo, el texto del año no se desplaza; en mes actual hoy gris y no clicable; fuera del mes actual hoy con color primary y clicable.
- No nuevos diálogos, no cambios en ViewModel, DB, navegación, ni `*.kts/*.toml`.

## Fuera de alcance

- Partir `MonthYearSelectorDialog` en mes-solo / año-solo.
- Medición de texto en runtime (`onTextLayout`).
- Tween 150/400 ms en header, `remember` keys nuevas, migraciones Room.
