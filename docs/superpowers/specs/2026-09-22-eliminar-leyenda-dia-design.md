# Design: Eliminar leyenda "Hoy es el día X de Y" del panel de detalle de día

**Fecha:** 2026-09-22  
**Estado:** aprobado en conversación

## Objetivo

Al seleccionar un día, el panel inferior muestra un badge (punto de color + TRABAJO/LIBRE) y debajo la leyenda "Hoy es el día 7 de 9 en Libre, faltan 1 días para tu próximo turno" (o variante en trabajo). La leyenda es redundante con la información del calendario. Se elimina sin dañar otros detalles ni el rendimiento.

## Alcance

- **Se elimina:** el `Text` de `summary` en el panel; el campo `summary` y su construcción de strings; `calculateStatus` y `ShiftDayStatus` si quedan sin usos.
- **Se conserva:** badge de turno (punto + label), tarjeta de feriado (`holidayName`), tarjeta de pago (`payInfo`), navegación, grid del calendario (`isWorkDay` / `calculateGridIsWork`), animaciones y persistencia.

## Cambios por archivo

### 1. `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt`

- Sustituir:
  ```kotlin
  val rotaStatus = remember(...) { ShiftCalculator.calculateStatus(selectedDate, config) }
  val isWork = rotaStatus.isWorkDay
  ```
  por:
  ```kotlin
  val isWork = remember(selectedDate, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
      ShiftCalculator.isWorkDay(selectedDate, config)
  }
  ```
  (mismas keys de `remember` relevantes a la lógica de días; labels no afectan al booleano).
- Borrar el bloque `Text(text = rotaStatus.summary, ...)` (líneas ~201–206).
- No tocar badge, feriado, pago, divider, ni estructura del `Column`.

### 2. `app/src/main/java/com/example/utils/ShiftCalculator.kt`

- Eliminar `data class ShiftDayStatus` y `fun calculateStatus`.
- Mantener `resolve`, `isWorkDay`, `calculateGridIsWork` y la caché sin cambios.

### 3. `app/src/test/java/com/example/utils/ShiftCalculatorPerfTest.kt`

- El test `isWorkDay matches calculateStatus for full grid` compara dos rutas que serían idénticas si solo quedara `isWorkDay`; se reescribe para assertar resultados conocidos del ciclo (p. ej. ancla = trabajo día 1, día dentro de libre = no-trabajo) manteniendo cobertura de la red completa, o se elimina si queda redundante con el resto de la suite.

## Datos y errores

- Sin cambios de persistencia, migraciones Room ni entradas de usuario.
- Fallback de fecha ancla inválida en `resolve` no se modifica.

## Rendimiento

- Menos trabajo: no se alocan strings de `summary` al seleccionar un día.
- Grid y `resolve` con caché intactos.

## Pruebas / verificación

1. `.\gradlew.bat :app:testDebugUnitTest` — suite completa (38 pruebas).
2. `.\gradlew.bat :app:compileDebugKotlin`.
3. Comprobación manual: badge, feriado CR, tarjeta de pago siguen visibles; la leyenda no.

## Fuera de alcance

- Rediseño del badge o del panel.
- Cambios en cálculo de turnos, feriados o días de pago.
