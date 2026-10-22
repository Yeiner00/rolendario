# Plan 062: fecha y Agregar juntos, notas con fondo tenue

Fecha: 2026-10-21. Solicitud: aplicar la referencia del panel con fecha sin año
y Agregar a su derecha, centrados verticalmente; fondo tenue para las notas.
Después hacer commit y push y preparar el APK para instalarlo más adelante.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt`: mover el botón
  existente a la cabecera fija, fecha sin año, separación y centrado vertical.
- `app/src/main/java/com/example/ui/screens/DayNoteEditor.kt`, solo `DayNotesList`:
  fondo translúcido por tema, texto principal opaco y hora secundaria más tenue.
- Nueva regresión `app/src/test/java/com/example/ui/screens/DayDetailHeaderTest.kt`
  para texto completo en pantalla estrecha/fuente ampliada, acción de Agregar y
  permanencia de la cabecera al desplazar las notas.
- `CalendarCompatibilityTest.kt` y `DayPanelGesturePerformanceTest.kt`: adaptar
  las fechas esperadas a la retirada del año solicitada, conservando nombres
  y el resto de comprobaciones, incluida la apertura del panel durante el gesto.
- `DayPanelWindowRegressionTest.kt`: añadir una nota al caso de transferencia
  de scroll para mantener contenido desbordante tras compactar la cabecera,
  y comprobar la contracción durante el gesto antes de soltar el dedo, sin
  retirar ni relajar las comprobaciones de desplazamiento y transferencia.
- `README.md`, `plans/README.md` y este plan. Mantener el ajuste pendiente del
  plan 061 (mes/año 6 dp y HOY 17 sp) en un commit propio antes de este cambio.

## Reglas

- Fecha con hasta dos líneas; botón con área táctil mínima de 48 dp, sin
  superposición. No reducir globalmente la letra ni cambiar los tags existentes.
- Cabecera fuera del scroll, avisos fijos antes de las notas como hasta ahora.
- Color de tarjeta derivado de cada tema, sin blur, sombra nueva ni opacidad
  aplicada a toda la tarjeta. Conservar esquinas de 8 dp y edición al tocarla.
- Sin cambios en calendario, marcadores, gestos, DB, permisos ni recordatorios.
- La solicitud actual autoriza el push a pesar de la regla general de AGENTS.md.
  Publicar los commits locales pendientes por avance normal, sin forzar historia.
- Preparar APK optimizado con identidad del commit y SHA-256; no instalar ahora.

## Verificación y entrega

- Pruebas relevantes del panel/notas y fuente ampliada con métricas NATIVE.
- Validación canónica offline con performance y revisión del diff.
- Commits locales separados para 061 y 062; verificar staged diff, estado final
  y SHA de `origin/main`. Conservar APK e información de identidad en
  `.build-outputs/plan062/`.

## STOP conditions

- Cambios concurrentes no delimitables: conservarlos y detener esa edición.
- Recortes, solapamientos o fallos funcionales: corregir antes de publicar.
- Necesidad de DB, dependencias o gestos: detener esa ampliación.
- Remoto divergente o publicación rechazada: no forzar ni reescribir historia;
  conservar commits y APK, diagnosticar y reportar el impedimento.

## Estado

DONE. Implementado el encabezado fijo, con fecha sin año y botón centrado
verticalmente; tarjetas de notas sin borde con fondo `onSurface` al 8 % en oscuro
y 4 % en claro. Texto principal opaco y hora en `onSurfaceVariant`.

- Foco de panel/notas/cabecera: **33/33**, sin fallos ni omitidas. Incluye dos
  regresiones NATIVE de fecha larga en 320 dp/fuente 1,3 y cabecera fija con
  Agregar/edición funcionales durante el desplazamiento.
- Fechas esperadas de compatibilidad ancha y apertura del panel adaptadas al
  formato sin año, manteniendo nombres y comprobaciones de interacción.
- Revisión de siete temas: contraste calculado del texto principal >=10,64:1
  y hora >=7,23:1 sobre la tarjeta compuesta; sin cambios de paletas.
- Validación canónica offline con performance correcta: **180/180**, sin fallos
  ni omitidas. Kotlin, debug y ambos APK optimizados correctos; lint con 0 errores
  y los mismos 7 avisos anteriores. Evidencia en `.build-outputs/plan062/verified/`.
- APK optimizado preparado para una instalación posterior; firma, paquete,
  variante no depurable y SHA-256 comprobados. Entrega y publicación vinculadas
  al commit final en `.build-outputs/plan062/verification.json`. Sin instalación
  ni afirmación de revisión visual física o medición de FPS.
- La primera suite completa dio 179/180: el caso de transferencia no tenía ya
  contenido desbordante. Al añadir una nota se detectó otro supuesto del oráculo:
  tras volver al inicio, soltar antes del umbral hace snap de regreso a Expanded.
  Se comprueba ahora scroll en cero y panel desplazado con el dedo aún apoyado;
  se mantiene la comprobación previa de no moverlo mientras queda scroll.
  Las seis regresiones de ventana pasan. No se cambió la lógica del producto;
  logs iniciales y diagnóstico conservados, sin exclusiones ni umbrales nuevos.
