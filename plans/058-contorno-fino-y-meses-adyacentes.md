# Plan 058: contorno fino y visible en meses adyacentes

Fecha: 2026-10-21. Solicitud: probar el contorno del período en 0,75 dp y
corregir su pérdida de contraste en los días fuera del mes mostrados en la captura.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt`: reducir el trazo
  a 0,75 dp y aplicar el color de contorno para el fondo de meses adyacentes.
- `app/src/main/java/com/example/ui/theme/CalendarAppearance.kt`: mantener
  colores opuestos y escoger un contorno legible sobre `outsideMonth`.
- `app/src/test/java/com/example/ui/theme/CalendarAppearanceTest.kt`: ampliar
  la regresión de contraste a los dos períodos fuera del mes en los siete temas.
- `README.md`, `plans/README.md` y este plan.
- Conservar fondo gris, números atenuados, círculo de hoy, presión de selección,
  cálculo del bloque, fechas, identidad de celdas y gestos. Sin DB ni dependencias.

## Regla visual

- Contorno de 0,75 dp; conservar los 2 dp hacia dentro y el tamaño de la celda.
- En el mes visible, mantener el color del período contrario.
- Fuera del mes, conservar ese color si contrasta al menos 3:1 sobre el gris.
  Si no alcanza, usar el color del otro período de la misma paleta. Las siete
  paletas ofrecen una alternativa de al menos 4,89:1; sin colores fijos nuevos.
- La excepción afecta solo al contorno del período, no al círculo de hoy.
- Calcular los colores una vez por tema, sin trabajo adicional por fotograma.

## Verificación y entrega

- Regresión de contraste con los casos de la captura y ambos tipos de período.
- Suite canónica offline con performance y revisión del diff.
- Instalar la versión optimizada para probar el ajuste en el teléfono que el
  usuario está revisando; actualizar con `adb install -r`, verificar SHA y apertura.
- Mantener aislado el ajuste en un commit local; sin push ni medición de FPS.

## STOP conditions

- Cambios concurrentes no delimitables: conservarlos y detener esa edición.
- Necesidad de cambiar datos, dependencias o gestos: detener esa ampliación.
- Pérdida de contraste o regresión funcional: corregir antes de instalar.
- Teléfono ausente o instalación rechazada: conservar el APK y reportar, sin
  desinstalar ni borrar datos para forzar la actualización.

## Estado

DONE. Ajuste implementado y validado; instalación de prueba pendiente de conexión.

- Trazo de 0,75 dp con la franja exterior original de 2 dp, sin cambiar medidas.
- Ambos períodos mantienen el color contrario dentro del mes. Sobre el gris de
  meses adyacentes se usa el color de la misma paleta que sí contraste; mínimo
  actual de 4,89:1 en los siete temas. Hoy y selección no cambian.
- Regresión específica del borde azul sobre gris de la captura y comprobación
  de contraste para trabajo/libres fuera del mes en las siete paletas.
- Validación canónica offline con performance: **177/177**, sin fallos ni
  omitidas; Kotlin, APK debug, APK performance y runner optimizado correctos.
- Lint: 0 errores y 6 avisos (4 `GradleDependency`, 1 `ModifierParameter`,
  1 `RedundantLabel`). Evidencia en `.build-outputs/plan058/final/`.
- Revisión del diff sin defectos; colores calculados una vez por tema y lecturas
  animadas solo en dibujo/capa. Sin cambios en gestos, DB ni dependencias.
- ADB no detecta ningún teléfono al cerrar la validación. APK conservado;
  conexión solicitada para instalar sin borrar datos. Evidencia de detección en
  `.build-outputs/plan058/device/`. Sin revisión perceptual física ni FPS.
