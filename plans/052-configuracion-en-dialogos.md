# Plan 052: configuración directa en ventanas

Fecha: 2026-10-20. Solicitud: Rol, Etiquetas y Temas en el menú de tres puntos;
simplificar el rol y guardar o cancelar cada ventana, incluido el toque fuera.
Autorización posterior: «commit de los cambios, no instalar». Commit local
selectivo de esta configuración; sin instalación ni push.

## Análisis

Para un ciclo fijo de W días trabajados y F libres basta W, F y el primer día
de un bloque de trabajo. No basta cualquier día trabajado intermedio. La UI
usará «Próximo inicio de trabajo» con esa aclaración. Esto cubre los ciclos
regulares del producto; no representa patrones irregulares ni excepciones.
Un anclaje FREE existente equivale a WORK en fecha + F. Desplazar ese inicio
por ciclos completos hasta hoy o después conserva todos los días del calendario.
La conversión es un borrador: abrir/cancelar no escribe datos.

## Alcance autorizado

- `app/src/main/java/com/example/{MainActivity.kt,ui/screens/}`: menú directo,
  diálogos, borradores, selector de fecha y tema con confirmación explícita.
- Pruebas afectadas en `app/src/test/java/com/example/`: cálculo equivalente,
  validación, restauración, guardado/reintento y descarte de cambios.
- `app/src/androidTestPerformance/java/com/example/CalendarGestureInstrumentation.java`:
  adaptar solo el regreso desde ajustes a Cancelar; conservar recorridos y tags.
- `README.md`, `plans/README.md` y este plan.
- Retirar `symbol_settings.xml`, `symbol_arrow_back.xml` y
  `symbol_arrow_forward.xml`, usados solo por los accesos/pantallas retirados;
  actualizar su inventario en `docs/material-symbols.md`.
- Sin cambios a DB, esquemas, dependencias, Gradle, notas ni gestos del calendario.

## Pasos y verificación

1. Convertir anclajes existentes a próximos inicios equivalentes sin persistirlos.
2. Mostrar los tres accesos y ventanas con borradores restaurables; Guardar
   persiste, Cancelar/atrás/fuera descartan. Tras pulsar Guardar, esperar su
   resultado; un fallo conserva la ventana y permite reintentar.
3. Actualizar regresiones de interacción y añadir equivalencia para WORK/FREE,
   días previos/posteriores, ciclos asimétricos y límites 1..31.
4. Ejecutar las tareas de `Validate-Project.ps1 -Offline -IncludePerformance`,
   revisar diff y registrar resultados. En este árbol compartido, usar un init
   script local ignorado que redirige `buildDirectory` y `--project-cache-dir`
   a `.build-outputs/plan052-*`, junto al init de validación canónico: evita
   interferencias entre compilaciones sin modificar scripts ni Gradle versionados.
   La prueba física se informa aparte.

## STOP conditions

- Ediciones ajenas concurrentes imposibles de delimitar: parar esa edición.
- Necesidad de modificar DB, dependencias o borrar datos: parar e informar.
- Pérdida de equivalencia del rol guardado o escritura al cancelar: resolver
  antes de cerrar el plan.
- Fallo de entorno/dispositivo: conservar evidencia y reportar el límite.

## Estado

DONE: validación automatizada y commit local autorizados; sin instalación.

## Ejecución y evidencia

- Tres accesos directos y diálogos con Guardar/Cancelar. Cancelar, atrás y
  toque exterior descartan el borrador, incluido el tema. Una escritura ya
  confirmada espera su resultado; los fallos conservan el formulario y permiten
  reintentar. Los borradores sobreviven a restauración y emisiones de Room.
- Rol: solo días trabajados, libres y próximo inicio de trabajo, aclarado como
  primer día de un bloque. Los anclajes FREE se convierten a WORK equivalentes
  solo en el borrador; abrir/cancelar no escribe la configuración.
- Regresión de equivalencia para todas las parejas 1..31, WORK/FREE, anclajes
  pasados/futuros y fechas antes/después del inicio. Prueba de guardado de un
  anclaje FREE sin desplazar el calendario ni perder etiquetas.
- Durante la ejecución aparecieron cambios concurrentes de calendario/notas.
  Se conservaron; el commit solo selecciona esta configuración, incluida la
  adaptación de todas las llamadas de prueba a la firma de `MainScreen`.
- La suite del árbol compartido dio **166/167**: falló una prueba nueva del
  calendario semanal (`note_marker` no visible), fuera de esta entrega.
  Se creó por ello una copia del árbol preparado para el commit, sin el cambio
  semanal. La primera copia detectó una llamada de prueba sin adaptar; se
  incluyó y se actualizó la base al commit ajeno `39ff354` ya integrado localmente.
- Sobre esa copia exacta, el script canónico completó **161/161**, sin fallos
  ni omitidas; compile/assemble debug y lint correctos (0 errores, los mismos
  6 avisos preexistentes). Ambos APKs optimizados y su runner completaron R8
  correctamente. El script canónico terminó con código 0. No se han instalado APKs.
- Evidencia local ignorada: `.build-outputs/plan052-targeted.log`,
  `plan052-dismiss.log`, `plan052/final/full-validation.log`,
  `plan052-exact-first.log`, `plan052-exact-validation.log` y
  `plan052-staged-source/.build-outputs/plan052-exact/`.
- Copia validada mediante:

```powershell
# Ejecutado dentro de .build-outputs/plan052-staged-source/
.\scripts\Validate-Project.ps1 -Offline -IncludePerformance -OutputDirectory '.build-outputs/plan052-exact'
```

Sin cambios de DB, dependencias ni ajustes globales. No hay prueba física ni
afirmación de FPS; se respeta «no instalar».
