# Seguimiento de estabilidad y perfil de fluidez

Continuacion del plan 065 mediante el plan 066, 22 de octubre de 2026.

## Comprobaciones cerradas

- Suite completa: **193/193 correctas**, sin exclusiones ni omitidas.
- Kotlin, debug, lint y APKs optimizados de app/runner: correctos.
- Lint pasa de **10 a 4 advertencias**, con cero errores. Las cuatro restantes
  son avisos de versiones disponibles de Core, Compose BOM y AndroidX Test
  core/runner. No se cambian dependencias para silenciar esas notificaciones.
- MainViewModel exige recibir SavedStateHandle en ambos constructores. La
  Factory entrega el de la Activity; las pruebas entregan su handle de forma
  explicita. Ya no es posible crear accidentalmente un modelo productivo sin
  conectar su restauracion. Se eliminan los tres avisos VisibleForTests.
- Se retiran el label de Activity duplicado respecto al de Application y el
  vector symbol_today sin consumidores. El Modifier del panel tiene el default
  convencional; su altura de 320 dp pasa a las llamadas que usaban ese default.
  Las llamadas con altura propia y el boton del plan 063 conservan sus medidas.

## Borrador en el telefono

**Prueba fisica correcta en Redmi 25062RN2DL, API36.** El runner abre la Activity
con el mismo extra note_date que usa un recordatorio, espera su consumo, abre
el editor y escribe un marcador temporal. Recrea realmente la Activity y exige
que el nuevo editor contenga el texto completo. No pulsa Guardar.

El dialogo tiene su propia ventana: el intento anterior mediante SET_TEXT no
permitia certificar el caso. Esta prueba localiza el editor enfocado de la
ventana de la propia app y usa su InputConnection publico, sin eventos globales
ni cambios de seguridad del telefono. La ruta normal de gestos del runner se
mantiene separada mediante un argumento opcional.

Resultado nativo:

```text
draft_smoke=notificationIntent=true activityRecreated=true draftSurvived=true noteSaved=false
Verified draft recreation completed; no note saved
INSTRUMENTATION_CODE: -1
```

Esto comprueba recreacion de Activity despues de un intento de apertura desde
aviso. No es una prueba de entrega de una alarma real ni de muerte del proceso.
La restauracion con un ViewModel nuevo sigue cubierta por la suite JVM.

Reproduccion con la app y runner propios instalados y telefono desbloqueado:

```powershell
adb -s <serial> shell am instrument -w -r -e draft_only true com.aistudio.turnosync.kxtunv.test/com.example.CalendarGestureInstrumentation
```

APK instalado con -r, conservando datos, y SHA256 local/instalado coincidente:
`aeab438a220a4f68f99bc6dfbcdf791799aaa4665f3bc2ed2019a91c666d273e`.
La app queda abierta y el log AndroidRuntime del proceso final no contiene errores.

## Perfil: dos objetivos concretos

Se analiza localmente la traza integra **20261022-164505** del APK del plan 065
(`a7863a6c...2388e`), no una captura nueva del APK de este seguimiento. Las tres
ventanas y todas las predicciones ya fueron verificadas sin perdidas.
El nuevo `scripts/calendar-cpu-profile.sql` reproduce el analisis. Identifica
proceso, hilo, ventana y superficie; enlaza cada callback UI con su token de
FrameTimeline. Los tiempos de fases son inclusivos: pueden solaparse y no se
suman como si fueran tiempo CPU exclusivo.

| Recorrido | Superficies | App Deadline Missed | Callback empieza despues de todo su plazo |
|---|---:|---:|---:|
| Meses nuevos | 642 | 20 | 12 |
| Meses repetidos | 1302 | 22 | 14 |
| Panel vertical | 661 | 81 | 0 |

1. **Precarga de meses:** seis callbacks tardios de meses nuevos tienen un
   intervalo previo ocupado por `compose:lazy:prefetch:idle_frame`, en el mismo
   hilo principal. Su solapamiento con la espera del callback es de 29.348 a
   64.985 ms. Cuatro casos de meses repetidos muestran 14.263 a 15.273 ms.
   Esto localiza trabajo que retrasa esos callbacks. Aun no demuestra que
   desactivar la precarga mejore el recorrido completo: podria trasladar el
   coste al momento de mostrar la pagina. Hace falta contrastar dos variantes.
2. **Panel vertical:** de las 661 superficies enlazadas, los 81 casos con
   App Deadline Missed emplean en promedio 10.340 ms en el callback UI, con
   4.664 ms en medida/layout y 3.889 ms en dibujo Compose. La recomposicion
   ocupa 0.383 ms de media. El callback mas lento dura 20.408 ms; contiene
   11.154 ms de medida/layout y 7.726 ms de dibujo. La siguiente investigacion
   debe centrarse en restricciones/medicion y dibujo durante la expansion,
   conservando identidad de las 42 celdas, seguimiento del dedo y accesibilidad.

Las etiquetas Buffer Stuffing describen acumulacion de buffers y mayor latencia;
no equivalen por si solas a una pausa CPU de la app. Esta interpretacion y la
distincion de App Deadline Missed siguen la
[documentacion de FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline).
No se convierten esos recuentos en FPS ni se atribuyen todos los retrasos al
mismo mecanismo. El GC de fondo tampoco se interpreta como una pausa completa
del hilo UI durante toda su duracion.

**Seguimiento posterior:** las variantes controladas del plan067 y sus resultados
estan en [optimizacion del calendario](optimizacion-calendario-2026-10-22.md).
Conserva dos reducciones de trabajo del panel y mide un ahorro pequeno; la
precarga y la mejora global de FPS siguen sin darse por resueltas.
La referencia anterior al plan 065 no completo el recorrido vertical,
por lo que no sirve como antes/despues equivalente. Los arreglos de estabilidad,
la reduccion de composicion de notas y el cierre de lint no certifican por si
solos una mejora global de FPS.

## Evidencia

Todo lo generado permanece local e ignorado en `.build-outputs/plan066/`:
`final/full-validation.log`, `final/lint-debug.xml`,
`final/performance-build.log`, `device-draft.log`, `profile-final.csv`,
`profile-final.log`, `installed-sha.txt`, `runtime-final.txt` y `verification.json`.
La traza privada permanece en `.build-outputs/bench-036/20261022-164505/`.

Validacion ejecutada:

```powershell
.\scripts\Validate-Project.ps1 -Offline -IncludePerformance -OutputDirectory .build-outputs/plan066/final
```

Sin cambios de DB v7, esquemas, datos, dependencias, duraciones o coordinacion
de gestos. Cambios anteriores conservados. Sin commit ni push.
