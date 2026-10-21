# Plan 056: resaltado suave del bloque seleccionado

Fecha: 2026-10-21. Solicitud: al tocar un día, resaltar suavemente todos los
días de su bloque continuo de trabajo o libres, siguiendo el video aportado.
Commit local solicitado; se conserva la instrucción de no instalar todavía.

## Alcance autorizado

- `app/src/main/java/com/example/utils/ShiftCalculator.kt`: límites del bloque
  continuo que contiene una fecha, reutilizando la configuración resuelta.
- `app/src/main/java/com/example/ui/screens/CalendarGrid.kt`: brillo leve del
  bloque seleccionado con transición de 150 ms y lectura animada en dibujo.
- `app/src/main/java/com/example/ui/theme/CalendarAppearance.kt`: color del brillo.
- Pruebas de límites en `utils`, interacción en `ui/screens` y contraste en
  `ui/theme`, bajo `app/src/test/java/com/example/`.
- `README.md`, `plans/README.md` y este plan.
- Sin DB, dependencias, cambios de gestos, claves de celdas ni filas semanales.

## Criterio visual y comportamiento

El video muestra un resaltado del bloque continuo seleccionado. No iluminar
otros bloques del mismo color. Mantener el borde del único día seleccionado,
el indicador de hoy y todos los marcadores. Incluir la parte visible del bloque
en meses adyacentes; respetar movimiento reducido. El brillo debe funcionar
en todos los temas sin reducir el contraste de los números de trabajo/libres
del mes actual por debajo de 4,5:1.

## Verificación

1. Probar límites de trabajo/libres, anclajes WORK/FREE, fechas anteriores al
   anclaje, ciclos asimétricos, años/meses y bisiestos.
2. Comprobar que el toque cambia solo el bloque resaltado y mantiene una única
   selección; conservar identidad de nodos, marcadores y regresiones semanales.
3. Ejecutar validación canónica offline con performance, revisar diff y hacer
   commit selectivo. Sin instalación, capturas de app ni afirmaciones de FPS.

## STOP conditions

- Ediciones concurrentes no delimitables: conservar y detener esa edición.
- Cambios necesarios en DB, dependencias o gestos: detener la ampliación.
- Pérdida de selección, marcas, contraste o estabilidad: corregir antes del commit.
- Fallo de entorno: conservar evidencia; no alterar ajustes globales ni datos.

## Estado

DONE. Video revisado mediante fotogramas locales, solo como referencia.
Validación automatizada completada; entrega mediante commit local, sin instalar.

## Evidencia automatizada

- Bloques calculados con los límites completos del ciclo, incluidos días
  anteriores al anclaje, WORK/FREE, extremos 1/31 y cruces de mes/año/bisiesto.
- Brillo del 8 % hacia blanco con transición de 150 ms (0 con movimiento
  reducido), leído solo en dibujo. Se conservan `key(date)` y las filas del
  calendario; no hay cambios en sus gestos o tamaño.
- Dos pruebas UI comprueban bloques separados, misma selección de día,
  fechas adyacentes al mes, cambio de configuración, identidad de nodos y
  marcadores; una tercera mantiene el recuento de recomposiciones
  estable durante los frames del brillo, tras aplicar la selección.
- Primer oráculo de marcadores corregido: enero incluye Salario Escolar además
  de dos quincenas. Se compara la identidad de todos los marcadores antes y
  después del toque. El reloj manual de la prueba requiere publicar el cambio
  de snapshot antes de medir los frames; se verifica la nueva selección antes
  de tomar el contador, sin relajar su igualdad posterior.
- Validación final: **173/173**, 0 fallos/omitidas y sin exclusiones;
  `compileDebugKotlin`, `assembleDebug` y lint correctos. Lint: 0 errores y
  los 6 avisos anteriores (4 `GradleDependency`, `ModifierParameter`,
  `RedundantLabel`). Contraste verificado en los siete temas: texto ≥4,5:1
  y borde de selección ≥3:1 tras iluminar el fondo.
- `assemblePerformance` y `assemblePerformanceAndroidTest`: correctos con R8.
  El validador canónico completo terminó con código 0.
- Sigue apareciendo el diagnóstico interno KSP/AWT conocido, sin impedir
  compilación ni pruebas; no se atribuye al producto ni se declara resuelto.
- Evidencia final en `.build-outputs/plan056/final/`. Los intentos previos y
  las pruebas enfocadas permanecen en `.build-outputs/plan056/`.
- Sin instalación, revisión visual física ni conclusión de FPS.
