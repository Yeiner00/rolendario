# Diseño: Pager fluido infinito entre meses

Fecha: 2026-09-07
Estado: Aprobado por usuario, pendiente plan de implementación

## Problema

El cambio de mes usa `detectHorizontalDragGestures` que solo acumula `dragAmount`
y al soltar (`onDragEnd`, umbral 100px) llama `prev/nextMonth()`, luego
`AnimatedContent` anima 180ms (`MainScreen.kt:271-300`, `405-419`).
Durante el arrastre nada se mueve, por eso se siente tarde y no sigue al dedo.

## Objetivo

- El mes sigue al dedo 1:1 al arrastrar, al soltar completa con snap.
- Swipe infinito en ambas direcciones.
- Sin regresiones: tap en día, leyenda, tarjeta detalle fija 320dp, FAB, diálogo mes/año.

## Decisión

Opción A: `HorizontalPager` infinito de Foundation. Descartados B (offset manual,
fondo vacío sin vecino precargado) y C (librería externa, migración de feriados
CR / dots de pago / eventos).

## Arquitectura

- Reemplazar `AnimatedContent` + `pointerInput` horizontal por `HorizontalPager`
  en rama teléfono y rama tablet (>=600dp, panel izquierdo).
- `pagerState = rememberPagerState(initialPage = CENTER, pageCount = { Int.MAX_VALUE })`,
  `CENTER = Int.MAX_VALUE / 2`.
- `anchorMonth: YearMonth` fijado con `remember` al entrar.
- `monthForPage(p) = anchorMonth.plusMonths((p - CENTER).toLong())`.
- Cada página renderiza `CalendarDaysGrid` existente sin cambios, con su `YearMonth`.
- `beyondViewportPageCount = 1`.
- Eliminar el `pointerInput` horizontal del grid para no competir con el pager.
  Conservar drag vertical del panel detalle (eje distinto, el pager solo consume
  horizontal).

## Flujo de datos

- Swipe: `LaunchedEffect(pager.settledPage)` -> `viewModel.selectMonth(monthForPage(...))`.
  Se usa `settledPage`, no `currentPage`, para no actualizar por cada pixel.
- Externo (diálogo mes/año, hoy, botones): `targetPage = paginaActual +
  mesesEntre(currentMonth, nuevoMes)` -> `pager.animateScrollToPage(targetPage)`.
- `selectedDate`, leyenda, detalle, FAB consumen `currentMonth` sincronizado como hoy.

## Casos borde y rendimiento

- Fling multi-mes: el pager lo absorbe, una sola actualización al asentarse.
- Ancla: margen de ~1B de páginas por lado, sin overflow práctico.
- Páginas de 42 celdas memoizadas con `remember(currentMonth, config, dateIndex)`,
  una precargada por lado. Sin trabajo extra en hilo UI.

## Testing

- Unit: roundtrip `monthForPage` / `pageForMonth` (central = anchor, +1/-1).
- UI Robolectric: swipe izquierda/derecha cambia mes, diálogo sigue funcionando,
  tap selecciona día, tarjeta mantiene altura fija (extiende
  `MainScreenCalendarStabilityTest`).
- Manual en dispositivo: arrastre lento 1:1, soltar a medias hace snap, fling
  rápido no pierde el mes.

## Alcance

Solo navegación entre meses. No cambia cálculo de turnos, feriados, pagos,
eventos, ni estilos de celdas.
