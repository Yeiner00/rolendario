# Diseño: accesibilidad + limpieza de colores muertos — Rolendario

Fecha: 2026-09-08. Estado: aprobado por secciones (1-4) en conversación.

## Contexto

Auditoría con skill `modern-web-guidance` (guías `manage-recurring-intervals`,
`capture-location-agnostic-data`, `accessibility`, `performance`) sobre app
Android nativa Compose, sin superficie web. Hallazgos aplicables: indicador de
feriado solo por color, radios/errores poco anunciables, animaciones sin
respetar ajuste del sistema. Corrección a la auditoría: los colores
trabajo/libre ya no se eligen en UI (`SettingsScreen` solo tiene Rol y
Etiquetas); `workColorArgb/freeColorArgb` viven como config muerta en
`ShiftConfig`, prefs y Room. Este diseño fija paleta y elimina esos campos.

Restricciones (`AGENTS.md`): Room con migraciones manuales + test de
migración, DB actual v5, sin `fallbackToDestructiveMigration`; `remember` con
keys explícitas; tween 150 ms panel; suite 38 pruebas con tags estables (no
renombrar); sin Hilt/Koin; `plans/` untracked con STOP conditions.

## Decisión de enfoque

Opción B: fases de accesibilidad + limpieza DB v5→v6. Se descarta reintroducir
picker de colores y se descarta borrar columnas sin migración probada.

## Sección 1 — Feriado sin depender solo del color

- `CalendarGrid.kt` (~210-217): la celda con feriado suma forma además del
  color (anillo/borde distintivo en la celda). Se mantiene el
  `contentDescription` existente (~179-183) con día, turno, feriado y
  selección.
- `CalendarLegend.kt` (~79-82): la entrada “Feriado” usa la misma forma que
  el grid, no solo caja de color.
- Paleta trabajo/libre pasa a constantes del tema; antes de fijarla se
  verifica contraste 4.5:1 texto y 3:1 no-texto.
- Sin cambios en DB, prefs, tags de test ni animaciones.
- STOP: si los valores fijos no dan el contraste, parar y proponer paleta
  alternativa en vez de fijarla.

## Sección 2 — Formularios anunciables

- Solo `SettingsScreen.kt`: radios de anclaje (~324-343) agrupados con
  semántica de grupo seleccionable; errores inline
  (`workError/freeError/dateError` con `supportingText`) expuestos como
  región viva para TalkBack.
- Sin cambiar validaciones (rango 1..31, fecha por selector), sin renombrar
  tags.
- STOP: si el anuncio interfiere con el foco del `DatePickerDialog` o genera
  doble lectura, parar y dejarlo como deuda documentada.

## Sección 3 — Respetar “quitar animaciones” del sistema

- `tween(150)` del panel (`MainScreen.kt:119`) y `tween(220)` de ajustes
  (`SettingsScreen.kt:125-130`) consultan el ajuste de accesibilidad de
  Android; con animaciones quitadas van al estado final sin animar.
- Sin cambiar duraciones por defecto.
- STOP: si leer el ajuste exige hilo nuevo en composición o rompe los tests
  de estabilidad del pager, parar y documentar como deuda.

## Sección 4 — Limpieza DB v5→v6

- Eliminar `workColorArgb/freeColorArgb` de `ShiftConfig.kt:13-14`; keys
  `KEY_WORK_COLOR/KEY_FREE_COLOR` y su lectura/escritura en
  `MainViewModel.kt:121-122,138-139`; usos en `CalendarGrid.kt:90-91`,
  `CalendarLegend.kt:68-69`, `DayDetailPanel.kt:172-173` (usan paleta fija de
  sección 1).
- Migración manual 5→6 con `DROP COLUMN` siguiendo el patrón de la 4→5
  (`AppDatabase.kt:70-75`), `exportSchema=true`, test de migración y ajuste
  de tests que construyen esos campos (`AppDatabaseMigrationTest`,
  `MainScreenCalendarStabilityTest`).
- Sin `fallbackToDestructiveMigration`.
- STOP: si `DROP COLUMN` falla en el SQLite del `minSdk 24` o el test de
  migración no pasa, parar y reportar; los campos quedan como deuda.

## Pruebas

- `:app:testDebugUnitTest` (38 pruebas) en verde antes y después de cada
  fase; nuevo test de migración 5→6; sin renombrar tags.
- Verificación manual: TalkBack en grid, formulario y errores; contraste de
  paleta fija; animaciones quitadas.

## Fuera de alcance

Fechas (`ShiftCalculator`, `CRHolidayConfig`) ya correctas como
location-agnostic; reintroducir picker; pagos/vacaciones/sync/Gemini;
cambios en `*.kts`/`*.toml`.
