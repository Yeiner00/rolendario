# Optimizacion del calendario: comparacion completada

Plan 067, autorizado mediante «adelante entonces», 22 de octubre de 2026.
Este informe distingue el candidato final de los ensayos anteriores.

## Candidato actual C

- CalendarWeekRows conserva las seis filas y sus 42 celdas compuestas. Solo
  mide las filas que intersectan el recorte, las mismas que ya colocaba antes.
  No cambia las formulas de altura/posicion, las keys, la seleccion ni el gesto.
- DayDetailPanel conserva el espacio de contenido y el estado de scroll. Cuando
  no hay notas, feriado, pago, carga ni error, usa un Spacer en lugar de medir una
  LazyColumn vacia. Con contenido, la lista diferida de 065 se mantiene.
- El cambio del boton Agregar del plan063 se conserva.

**195/195 pruebas correctas**, cero omitidas/exclusiones; compilacion Kotlin,
debug, lint y builds optimizados de app/runner correctos. Lint: cero errores y
cuatro avisos de versiones de dependencias, sin cambios de versiones.

La nueva prueba de medida reproduce el trabajo anterior de filas ocultas y
comprueba que el retorno al mes conserva identidad y visibilidad sin recomponer
por pixel. Se corrigio una asercion del propio test: volver al mes puede reutilizar
medidas validas previas; no se exige trabajo redundante. La nueva prueba de gesto
desde el espacio de un dia vacio colapsa el panel y conserva la fecha seleccionada.
Las regresiones de transicion, ventanas cortas, texto grande, marcadores, cabecera
y listas de 1/20/100 notas siguen pasando.

Instalado con -r, conservando datos, y SHA local/instalado coincidente:
`ebc32e74463513b751a2e28df15602ba6ee86427c07749c8601c1afbcc9b5988`.
La comparacion fisica se completo tras el desbloqueo. C1 y C2 verifican los
30 gestos y tres regresos desde ajustes con trazas integras, intercalando A6.
Se conserva C por eliminar trabajo que no produce contenido visible, mantener
las regresiones funcionales y observar un ahorro pequeno de medida en ambos
recorridos. No se afirma mejora global de FPS ni eliminacion de tirones.

## Protocolo y ensayos completados

Se guarda el APK exacto del plan066 como referencia A
(`aeab438a220a4f68f99bc6dfbcdf791799aaa4665f3bc2ed2019a91c666d273e`).
Todos los ensayos completos usan el mismo runner ya instalado, cuyos gestos
se envian a la propia ventana. No se reescribe su recorrido durante la comparacion.
Los seis meses visitados por primera vez coinciden en A y B. Se alternan variantes
para observar variacion por orden/estado del dispositivo.

- A1: 20261022-171215; A2: 20261022-171510.
- B1: 20261022-172423; A3: 20261022-172635.
- B2: 20261022-172912; A4: 20261022-173309.
- C1: 20261022-174830; A6: 20261022-175027; C2: 20261022-175351.

Cada una de las nueve capturas completa **30 gestos y 3 regresos desde ajustes**,
termina con los marcadores correctos y supera las seis verificaciones de
integridad de traza. Total: 270 gestos medidos y 27 regresos, sin contar intentos
abortados ni calentamiento/retorno fuera de las ventanas medidas.
No se guardan notas ficticias ni se cambia el rol del usuario.

Se registran temperaturas y estado termico antes de los recorridos posteriores:
34.6 a 36.6 grados de bateria, con estado termico 0 donde se consulta.
No hay una lectura previa exacta de bateria para A1; no se inventa.
FrameMetrics mantiene deadlines sospechosos y no se usa para certificar FPS.
Las fases CPU y entrega se extraen con scripts/calendar-cpu-profile.sql; los
tiempos inclusivos de fases distintas no se suman como CPU exclusiva.

## Primer ensayo B, no es el APK final

B combina la poda de medida fuera de pantalla con resolver los nombres
localizados una vez por mes al crear los datos del grid. SHA del ensayo:
`954c57b566eeb58d036f2a728dab0262754e8b9c1af71c12a936a453fd571213`.

| Variante | Medida/layout acumulada del recorrido vertical, ms | UI p95 vertical, ms | App Deadline Missed vertical |
|---|---:|---:|---:|
| A1 | 2257.394 | 8.960 | 54/661 (8.17%) |
| A2 | 2285.036 | 9.239 | 75/662 (11.33%) |
| B1 | 2157.127 | 8.982 | 46/660 (6.97%) |
| A3 | 2387.153 | 9.364 | 82/660 (12.42%) |
| B2 | 2272.783 | 9.646 | 73/660 (11.06%) |
| A4 | 2356.566 | 9.820 | 93/663 (14.03%) |

El ahorro de medida es modesto y el p95 se solapa con la variacion de referencia.
No se transforma una unica reduccion de recuento en una conclusion global de
fluidez. Las seis trazas no etiquetan superficies Dropped Frame en las ventanas;
esto no sustituye el resto de indicadores de latencia.

Para meses nuevos, los maximos de precarga idle son A=93.167/71.373/63.752/69.748
ms y B=71.572/65.231 ms. Se solapan: resolver nombres una vez por mes no elimina
la cola lenta. Ese experimento se retira del candidato C. Se mantiene la API
publica de Pager; no se usa reflexion ni banderas internas de prefetch. La fuente
oficial muestra que la desactivacion directa es interna para tests:
[PagerState de AndroidX](https://raw.githubusercontent.com/androidx/androidx/androidx-main/compose/foundation/foundation/src/commonMain/kotlin/androidx/compose/foundation/pager/PagerState.kt).

## Candidato final C y referencia intercalada A6

| Variante | Ventana vertical, ms | Muestras superficie | Medida/layout acumulada, ms | UI p50 / p95, ms | App Deadline Missed |
|---|---:|---:|---:|---:|---:|
| C1 | 13813.887 | 661 | 2146.991 | 7.016 / 9.170 | 55/661 (8.32%) |
| A6 | 13851.100 | 662 | 2238.816 | 7.319 / 9.120 | 56/662 (8.46%) |
| C2 | 13382.874 | 658 | 2145.867 | 7.010 / 8.899 | 46/658 (6.99%) |

Temperaturas de bateria antes de C1/A6/C2: 34.6/35.0/35.4 grados; estado termico
0. El mismo APK C se mide dos veces y se intercala el APK A exacto, usando el
mismo runner y protocolo. Las tres trazas superan los controles completos.

La medida/layout acumulada de C es un **4.10% y 4.15% menor** que A6 en esos
recorridos. Las ventanas tienen duraciones y cantidades de muestras ligeramente
distintas; normalizando por muestras de superficie, el descenso es 3.96% y
3.57%. Es un ahorro observado pequeno; no es un ensayo con intervalos de confianza
ni una garantia para todos los dispositivos. Las fases incluyen tambien el resto
de la pantalla: no se atribuye ese porcentaje a una sola de las dos ediciones.

El p95 UI de C1 no mejora frente a A6; el de C2 baja ligeramente. Se solapa con
la variacion de referencia anterior. No hay evidencia para vender una mejora
general de FPS o desaparicion de los tirones. Para meses nuevos, la precarga idle
maxima sigue en 65.030/62.938 ms en C, frente a 59.045 ms en A6: este coste no se
da por corregido. Persisten Buffer Stuffing y App Deadline Missed.

Las reducciones deterministas de trabajo quedan conservadas: semanas recortadas
sin medir y ausencia de una lista de contenido vacio. El experimento de nombres
localizados queda retirado; no se modifican APIs internas ni el coordinador del
pager para perseguir la variacion de la precarga.

El APK final tambien supera la prueba nativa del borrador: apertura mediante el
extra de recordatorio, texto temporal, recreacion real y texto conservado;
`Verified draft recreation completed` e `INSTRUMENTATION_CODE: -1`. No se guarda
la nota. Se confirma SHA instalado, app abierta y cero lineas AndroidRuntime
de error en su proceso final. No se repite la suite JVM tras editar documentos:
las fuentes productivas son las mismas que superaron 195/195 y los builds.

## Telefono y continuidad

El usuario pide mantenerlo despierto mientras come. El intento de ajuste general
es denegado por Android (WRITE_SECURE_SETTINGS); el comando del servicio de
energia tampoco aplica el cambio. El valor original y final de
stay_on_while_plugged_in es 0. No se cambia el bloqueo de seguridad ni se eleva
ningun permiso. Las ventanas del runner mantienen la pantalla encendida durante
las pruebas, pero no evitan el bloqueo entre recorridos largos de compilacion.

A5=20261022-173720 se detiene en la comprobacion inicial de pantalla despierta;
no inicia una medicion valida y se excluye de resultados. Tras el desbloqueo se
completan C1/A6/C2. La reinstalacion tras A6 es cancelada por Android una vez;
el usuario autoriza el reintento y acepta la instalacion, que termina correcta.
La ultima version instalada es C, con el SHA confirmado arriba. El ajuste de
pantalla sigue en su valor original 0; no hay un cambio que restaurar.

## Evidencia local

En .build-outputs/plan067/: baseline.apk, candidate.apk (B), final-candidate.apk
(C), baseline-source/, logs baseline-A1/A2/A3/A4, candidate-B1/B2, CSV de perfiles,
comparison.json, measurement-before/after.log, final-validation/, installed-sha.txt,
device-draft-final.log, runtime-final.txt, active-activity.txt, verification.json,
keep-awake-original.json y power-setting-after.txt. Las trazas privadas estan en
.build-outputs/bench-036/ bajo las nueve fechas indicadas.

No se modifican DB v7, esquemas, dependencias, datos o animaciones. Sin commit/push.
