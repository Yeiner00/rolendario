# Plan 057: hoy circular, selección presionada y contorno del período

Fecha: 2026-10-21. Solicitud: aplicar a la app el último ejemplo acordado,
usando colores opuestos de los períodos de cada tema.
Continuación del ajuste de períodos solicitado con commit local; sin push.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt`: sustituir brillo
  del bloque y marcos de selección/hoy por las tres señales aprobadas.
- `app/src/main/java/com/example/ui/theme/CalendarAppearance.kt`: regla común
  de colores trabajo/libres intercambiados; retirar el helper de aclarado.
- Pruebas de `CalendarBlockHighlightTest`, `CalendarAppearanceTest` y nuevas
  regresiones de marcadores bajo `app/src/test/java/com/example/ui/`.
- `README.md`, `plans/README.md` y este plan.
- Sin cambios de DB, dependencias, Gradle, cálculo del rol ni gestos/filas.

## Diseño aprobado

- Hoy: círculo alrededor del número con el fondo y texto del período opuesto.
- Selección: superficie al 96 % y sombra interior localizada, transición de
  150 ms (0 con movimiento reducido); caja y área de toque completas.
- Período: línea de 1 dp situada 2 dp hacia dentro, dejando una franja del fondo
  original. Usar libres para contornear trabajo y trabajo para contornear libres.
- La coincidencia de hoy/selección conserva las dos señales. Mantener notas,
  pagos, feriados, meses adyacentes, tipografía ampliada y semántica de selección.
- Conservar `key(date)` y leer animaciones solo en dibujo/capa, sin recomponer
  el calendario por fotograma ni variar el layout por píxel del panel.

## Verificación

1. Comprobar colores intercambiados y contraste en los siete temas; sin tonos
   fijos azul/amarillo ni overlay que reduzca el contraste del número.
2. Mantener pruebas de bloque y de identidad; añadir hoy con selección distinta
   y coincidente, área táctil/tamaño estables, marcadores y movimiento reducido.
3. Validación canónica offline con performance, diff y commit local selectivo.
   No instalar por esta solicitud ni afirmar FPS o revisión física.

## STOP conditions

- Cambios concurrentes no delimitables: conservar y detener esa edición.
- Necesidad de DB, dependencias o cambios de gestos: detener esa ampliación.
- Pérdida de contraste, selección, marcadores o estabilidad: corregir antes del cierre.
- Fallo de entorno: conservar evidencia; no modificar datos ni ajustes globales.

## Estado

DONE. Implementación y verificación automatizada completas; sin instalación ni push.

- Hoy usa el fondo y texto del período opuesto; el contorno del bloque utiliza
  ese mismo fondo. Pruebas de contraste y correspondencia en los siete temas.
- Selección al 96 % con sombra de borde, sin reducir el toque ni mover vecinos.
  Regresiones para coexistencia de hoy/notas/pago y movimiento reducido.
- Se conservan `key(date)`, las filas y la lectura de animaciones en dibujo/capa.
  La regresión de recomposición no detecta cambios por fotograma de la transición.
- Focalizadas: 14/14. Validación canónica
  `scripts/Validate-Project.ps1 -Offline -IncludePerformance`: 176/176, sin
  exclusiones; Kotlin, APK debug, APK performance y runner optimizado correctos.
- Lint: 0 errores, 6 avisos (4 `GradleDependency`, 1 `ModifierParameter`,
  1 `RedundantLabel`). Evidencia en `.build-outputs/plan057/final/`.
- No se ejecutó revisión visual ni medición de fluidez en un teléfono.
