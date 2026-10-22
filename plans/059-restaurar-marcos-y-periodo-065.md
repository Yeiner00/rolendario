# Plan 059: restaurar marcos y afinar el período a 0,65 dp

Fecha: 2026-10-21. Solicitud: conservar el contorno de períodos, bajarlo a
0,65 dp y recuperar el marcado de hoy/selección anterior al cambio de diseño.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt`: trazo de 0,65 dp,
  retirar círculo/escala/sombra y restaurar marcos y número anteriores.
- `app/src/main/java/com/example/ui/theme/CalendarAppearance.kt`: conservar la
  paleta del período y su contraste fuera del mes; retirar el texto del círculo
  que deja de utilizarse.
- `app/src/test/java/com/example/ui/screens/CalendarDayIndicatorsTest.kt` y
  `app/src/test/java/com/example/ui/theme/CalendarAppearanceTest.kt`: adaptar
  regresiones al comportamiento solicitado, manteniendo nombres/tags existentes.
- `README.md`, `plans/README.md` y este plan. Sin DB, dependencias ni gestos.

## Referencia y reglas

- Referencia leída: `620f61b`, anterior a `dc1499b`.
- Selección: marco exterior de 3 dp y radio de 4 dp. Hoy: mismo sistema de marco,
  de 2 dp, número ExtraBold con su color habitual. Coincidencia: prima selección.
- Colores originales: dentro del mes `selection` en trabajo y `selectionOnFree`
  en libres; fuera del mes `selection`. Sin imponer colores nuevos a los temas.
- Retirar círculo, presión al 96 % y sombra. Recuperar número en la distribución
  original, manteniendo notas/pagos/feriados y área táctil completa.
- Período: 0,65 dp, franja exterior de 2 dp, animación de 150 ms (0 con movimiento
  reducido). Conservar elección de colores opuestos y contraste sobre gris de 058.
- El marco exterior se dibuja encima del contorno fino: selección conserva su
  prioridad en esa celda y el resto del período mantiene su contorno individual.
- Conservar `key(date)`, las 42 celdas y lecturas animadas solo en dibujo.

## Verificación y entrega

- Reutilizar las regresiones de identidad, marcadores, límites de mes, gestos,
  tamaño/toque estables y movimiento reducido. Nombres históricos conservados;
  las aserciones se actualizan porque cambia el diseño solicitado.
- Validación canónica offline con performance y revisión contra la referencia.
- Commit local aislado, sin push. Instalar el APK optimizado para continuar la
  prueba en el teléfono, si está conectado; comprobar identidad y apertura.

## STOP conditions

- Cambios concurrentes no delimitables: conservarlos y detener esa edición.
- Ampliación a datos, dependencias o gestos: detener esa ampliación.
- Regresión de contraste del período, identidad o interacción: corregir antes
  de entregar. Los colores de los marcos recuperan la regla histórica exacta.
- Teléfono ausente o instalación rechazada: preservar APK y reportar, sin borrar
  datos ni desinstalar para forzar la actualización.

## Estado

DONE. Marcos originales restaurados y contorno del período afinado.

- Hoy: marco de 2 dp; selección: 3 dp, con prioridad al coincidir. Colores,
  esquinas y disposición del número coinciden con la referencia `620f61b`.
- Retirados círculo, reducción de tamaño y sombra. Contorno del período de
  0,65 dp, conservando 2 dp de franja y contraste fuera del mes en siete temas.
- Se mantiene la caja táctil completa, identidad de fechas, marcadores y gestos;
  contorno animado leído solo en dibujo. Retirado el color de texto del círculo
  que ya no tiene consumidores.
- Focalizadas: **15/15**. Validación canónica offline con performance:
  **177/177**, sin fallos ni omitidas; Kotlin, debug y ambos APKs optimizados
  correctos. Lint: 0 errores, 6 avisos (4 `GradleDependency`,
  1 `ModifierParameter`, 1 `RedundantLabel`).
- Evidencia en `.build-outputs/plan059/final/`; revisión estática sin defectos.
  La instalación de prueba registra SHA y apertura por separado en
  `.build-outputs/plan059/device/`. Sin medición de FPS ni valoración perceptual
  del resultado físico por el agente.
