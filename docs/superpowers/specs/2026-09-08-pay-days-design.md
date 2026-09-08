# Diseño: Días de pago (Activos 2026) en el calendario

- **Fecha**: 2026-09-08
- **Estado**: aprobado por el usuario (brainstorming: badge C, alcance Activos, año 2026, enfoque A)
- **No objetivos**: pensionados RTR/RCC, años distintos de 2026, fechas custom/editables, toggle en ajustes

## Contexto

Rolendario muestra turnos y feriados de Costa Rica con presupuesto de rendimiento muy trabajado (planes 016/017: follow-finger del panel, skip del grid por identidad, lookups baratos). El plan 002 eliminó la feature anterior de pagos (`custom_pay_dates`, columnas `showPayDates`/`payDateIndicatorStyle`, DB v5) porque eran fechas custom con tabla Room + settings sin uso real. Esta feature NO resucita eso: son fechas oficiales fijas (tabla MEP) de un solo año, como los feriados.

## Datos (tabla oficial Activos 2026, transcrita de la imagen)

| Mes | Quincenas | Especiales |
|-----|-----------|------------|
| Enero | 13, 28 | 23 Salario Escolar |
| Febrero | 13, 25 | — |
| Marzo | 13, 26 | — |
| Abril | 14, 27 | — |
| Mayo | 14, 27 | — |
| Junio | 12, 26 | — |
| Julio | 14, 28 | — |
| Agosto | 14, 26 | — |
| Setiembre | 14, 28 | — |
| Octubre | 14, 28 | — |
| Noviembre | 13, 26 | — |
| Diciembre | 14, 24 | 4 Aguinaldo |

Etiquetas: quincena 1 = "primera quincena", quincena 2 = "segunda quincena"; especiales con nombre propio. Si un día acumulara dos etiquetas, se unen con " · " (no ocurre en esta tabla; robustez).

## Arquitectura

Nuevo `object PayDayConfig` en `com.example.utils`, espejo de `CRHolidayConfig`:

- `fun getPayInfo(date: LocalDate): String?` — `if (date.year != 2026) return null`; luego `when` por `(month, day)` con las 24 quincenas + 2 especiales. Solo datos 2026; otros años sin marca y sin crash.
- Sin DB, sin migración Room, sin flows, sin settings. Costo por celda ≈ un `when` (mismo orden que el lookup de feriados).

Consumidores:

1. `CalendarDaysGrid.baseDays`: el `Triple(date, isWork, holiday)` pasa a llevar `payInfo` (mismo `remember`, mismas keys + nada nuevo que invalide).
2. `CalendarDayCell`: si `payInfo != null`, badge "₡" 8sp verde oscuro (`#0A5C36`) en esquina superior derecha; convive con el punto rojo de feriado; un solo badge por celda.
3. `DayDetailPanel`: si `payInfo != null`, tarjeta espejo de la de feriado con título "Pago de salario" y la etiqueta (p.ej. "Activos · segunda quincena", "Salario Escolar", "Aguinaldo"). Color: `tertiaryContainer`/`onTertiaryContainer` del tema (respeta modo oscuro; no dorado hardcodeado salvo que el plan verifique contraste).
4. `CalendarColorLegend`: fila "₡ Día de pago (Activos 2026)".

Sin toggle en ajustes (evita columna Room + migración v6): la tabla es solo-2026, siempre visible es el comportamiento correcto.

## Rendimiento (restricción dura)

- `payInfo: String?` es stable → no rompe el skip por identidad ganado en el plan 017 (mismo caso que `holidayName`).
- `MainScreen` no lee nada nuevo → cero recomposición extra del pager.
- Sin allocations por frame: el lookup ocurre una vez por mes en `baseDays` (recordado), no por frame.
- Criterio: suite verde + `PayDayConfigPerfTest` espejo de `CRHolidayConfigPerfTest` (42 lookups bajo el mismo umbral).

## Testing

- Unit `PayDayConfigTest`: las 24 quincenas devuelven su etiqueta, 23-ene → Salario Escolar, 4-dic → Aguinaldo, días normales → null, cualquier fecha 2025/2027 → null.
- UI (Robolectric, espejo de `HolidayMarkerTest`): badge visible el 13-ene-2026, ausente el 15-ene-2026; tarjeta en el detalle con la etiqueta; fila de leyenda presente.
- Perf: `PayDayConfigPerfTest` con el mismo umbral que feriados.
- Suite completa verde; tags existentes intactos (`calendar_grid`, `day_detail_panel`, `holiday_marker`); tag nuevo `pay_marker` para el badge.

## Fuera de alcance explícito

RTR/RCC, multiaño, edición de fechas, notificaciones de pago, toggle, cambios a `ShiftConfig`/Room/`MainViewModel`/navegación/animaciones.
