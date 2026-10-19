# Plan 038: saneamiento por fases

Fecha: 2026-10-19. Autorización: «creemos plan por fases y empecemos correcciones».
Base: auditoría 037 sobre `d059957`. Este plan sustituye las instrucciones de ejecución de 026–034 para los hallazgos reabiertos; sus registros se conservan como antecedentes.

## Fases y criterios de salida

| Fase | Hallazgos | Trabajo | Salida verificable | Estado |
|---|---|---|---|---|
| 1. Integridad y trazabilidad | F01, F02, F03; parte de F05/F12 | Migraciones por reconstrucción, guardados parciales transaccionales, inicialización sin reemplazar datos, pruebas honestas y reconciliación del índice | Regresiones que fallan antes del arreglo y pasan después; datos/esquemas preservados; suite y builds correctos | DONE (entregada hasta 8407ae8; 91/91 y builds correctos) |
| 2. Guardado y estado | F04, F06, F07, F08; resto de F12 | Resultado de guardado, errores recuperables, borradores restaurables, fecha actual y anclaje ISO | Pruebas de fallo/reintento, restauración, hoy y locales | DONE (commits 4e1f867/d3c2f3b, sin push; 109/109 y builds correctos) |
| 3. Compatibilidad y cobertura | F05, F09, F10, F11 | Rama ancha/diálogo/cálculo, iconos válidos, semántica y alcance anual de pagos | Pruebas funcionales y decodificación; verificaciones físicas documentadas aparte | DONE (local; 119/119, diez iconos válidos, debug/lint y builds optimizados correctos) |
| 4. Poda y estructura | F13, F14, F15 | Eliminar rutas/recursos/plantillas sin uso, separar formularios, consolidar catálogo/helpers/documentación | Búsqueda de consumidores, suite/build/lint; mismas funciones y gestos | TODO |

La primera entrega ejecutó la fase 1 y se publicó por autorización posterior. La fase 2 está commiteada sin push; la fase 3 está completada localmente y la fase 4 sigue pendiente. Cada fase registra rutas, verificación y límites antes de cerrarse. No marcar las fases futuras DONE por haber escrito el plan.

## Alcance de la fase 1

Se autoriza editar exclusivamente:

- `app/src/main/java/com/example/data/database/AppDatabase.kt`
- `app/src/main/java/com/example/data/dao/ShiftConfigDao.kt`
- `app/src/main/java/com/example/data/repository/ShiftRepository.kt`
- `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt`
- Pruebas de migración, repositorio y guardado bajo `app/src/test/java/com/example/{data,ui/viewmodel}/`.
- `plans/README.md`, notas de estado en planes 026–034, `AGENTS.md`, `README.md`, informe de auditoría y este plan.
- Diagnósticos e init scripts en `.build-outputs/fix-base-2026-10-19/`.

Sin cambios de versión DB, entidades, esquemas exportados, dependencias, Gradle, calendario/gestos ni UI en esta fase. No instalar APKs ni borrar datos de usuario. La solicitud posterior «commit y push» autoriza publicar selectivamente los cambios de esta entrega.

## Ejecución de fase 1

1. Agregar regresiones de migraciones con un adaptador de prueba que rechace SQL no disponible en SQLite antiguo; comparar esquema contra los JSON v5/v6 reales y preservar datos en cadenas hasta v6. Declarar que el adaptador no equivale a ejecutar un motor físico antiguo.
2. Convertir el test concurrente existente en intercalado determinista y comprobar la fila DAO en la precarga. Reproducir fallos antes de tocar producción.
3. Reconstruir tablas 4→5 y 5→6 con listas de columnas explícitas.
4. Inicializar con INSERT IGNORE y guardar patrón/etiquetas con UPDATE parcial en transacciones Room. Evitar lectura–copia–REPLACE de una fila completa desde el ViewModel. La caché se escribe después del éxito de DB; su deduplicación y resultado de UI se completan en fase 2.
5. Probar conservación de ambos cambios, dos repositorios sobre la misma DB, competencia con inicialización y rollback de transacción.
6. Ejecutar suite existente y nueva sin caché de resultados, compile/assemble debug, lint y build performance con runner. Excluir expresamente la captura de plantilla que sobrescribe una imagen versionada.
7. Actualizar el estado real de deuda y registrar resultados exactos. Mantener evidencias de la auditoría como fotografía previa.

## STOP conditions

- Cambio concurrente ajeno en un archivo objetivo: conservarlo y revisar antes de modificar; si no se puede delimitar, detener esa edición.
- Necesidad de cambiar entidad, versión DB, datos de usuario o dependencias: detener ese cambio y explicar la causa.
- Esquemas v5/v6 ausentes/inconsistentes: detener migraciones; no inventar JSON históricos.
- Pérdida de columnas conservadas, filas o etiquetas en pruebas: no cerrar fase hasta resolver.
- Fallo de entorno/instalación/dispositivo: conservar evidencia; no afirmar validación física ni modificar ajustes globales.

## Verificación y resultado

- Regresiones previas al arreglo: **11 ejecutadas, 7 correctas y 4 fallos esperados**. Tres fallos corresponden al SQL no portable y uno reproduce la pérdida de `Noche` al intercalar guardados.
- Tras corregir producción: **14/14** pruebas enfocadas correctas, incluyendo repositorios independientes, inicialización tardía y rollback por fallo de escritura.
- Se añadió además una prueba que abre DB v4/v5 con Room, migra y valida el esquema real; está incluida en la suite completa final.
- Suite final de fase 1: **91/91**, 0 fallos, 0 omitidas entre las seleccionadas. Exclusión explícita de `GreetingScreenshotTest`, cuyo efecto es escribir un PNG versionado; no se generaron capturas.
- `compileDebugKotlin`, `assembleDebug` y `lintDebug`: correctos. Lint: 0 errores y 15 advertencias preexistentes.
- Esquemas v5/v6 y versión DB sin cambios. Sin modificaciones de calendario/gestos ni UI.
- `assemblePerformance` y `assemblePerformanceAndroidTest -PdeviceTestBuildType=performance`: correctos, incluida optimización R8 de ambos APKs. No se instalaron ni se ejecutaron en un dispositivo.
- KSP volvió a imprimir la NPE interna AWT ya registrada en la auditoría; debug y performance terminaron correctamente. No se atribuye al producto ni se declara resuelta.
- La portabilidad se verifica con un guard de SQL, contraste con JSON exportado y apertura/validación por Room sobre el motor del host. No equivale a ejecutar SQLite antiguo ni una actualización física.
- Fases 2–4 siguen pendientes. F04 (resultado/errores de UI) y la deduplicación de prefs no se consideran resueltos por adelantar la escritura de caché hasta después del éxito de DB.

Evidencia local ignorada: `.build-outputs/fix-base-2026-10-19/{red,green-targeted,full-validation,performance-build}.log` y `lint-debug.xml`.

Reproducción de la validación completa (el init script local fuerza el task de tests, excluye únicamente la captura de plantilla y copia lint a la carpeta de evidencia):

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = 'C:\Users\usuario\AppData\Local\Android\Sdk'
.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin :app:assembleDebug :app:lintDebug --offline --no-configuration-cache --init-script .build-outputs/fix-base-2026-10-19/verify.init.gradle --console=plain
.\gradlew.bat :app:assemblePerformance :app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance --offline --no-configuration-cache --console=plain
```

La serialización de las operaciones compuestas la proporciona `@Transaction` en el DAO; se comprueba mediante el rollback y operaciones concurrentes contra Room real. Referencia de API: [Room Transaction](https://developer.android.com/reference/androidx/room/Transaction).

**Cierre de fase 1:** F01/F02 corregidos en código y F03 reconciliado en documentación local. F05/F12 y documentación de F15 avanzaron parcialmente. Fases 2–4 pendientes.

## Entrega Git autorizada

La solicitud posterior del usuario «commit y push» autoriza esta entrega en `main`.
Commits de producto: `7d3412e` (migraciones y regresiones) y `809b295` (guardado concurrente y pruebas). Documentación, auditoría y planes se entregan en un commit separado. Se excluyen los diagnósticos ignorados y el archivo histórico ajeno en `docs/superpowers/`. La verificación del SHA remoto se realiza después del push.

## Fase 2 — alcance y ejecución

Autorizada mediante «siguiente fase», sobre `8407ae8`, preservando el archivo histórico ajeno. Se autoriza editar `MainViewModel.kt`, `SettingsScreen.kt`, nuevos helpers de borrador/fecha actual bajo `ui/screens`, y únicamente el paso de `today`/activación de Hoy en `MainScreen.kt` y `CalendarGrid.kt`. También pruebas bajo `ui/screens` y `ui/viewmodel`, README, este plan, índice e informe. Sin cambios de DB, DAO, entidades, dependencias o Gradle, sin alterar el coordinador del pager, gestos, tamaños o animaciones.

1. Reproducir pérdida de borrador y éxito anticipado con regresiones UI antes de corregir producción.
2. Publicar estado de guardado por formulario desde el ViewModel: pendiente, éxito o error recuperable; bloquear duplicados mientras está pendiente y preservar cancelación. Confirmar/navegar solo tras éxito. Usar el snackbar existente para errores y progreso en el botón, sin filas de layout adicionales.
3. Conservar los seis campos y su baseline mediante estado guardado; las emisiones de Room actualizan solo campos sin editar. Probar ambos formularios, restauración y cambios externos.
4. Mantener un único escritor de caché desde el flujo Room, con deduplicación y observación durante la vida del ViewModel; nunca copiar un resultado antiguo de guardado sobre una emisión nueva.
5. Inyectar reloj para pruebas, exponer `today` y refrescarlo con ciclo de vida, medianoche y cambios de hora/zona mientras el calendario es visible. Conservar mes/día seleccionados hasta una acción explícita del usuario. Pasar hoy al grid y habilitar su botón según mes y selección.
6. Construir el anclaje con `LocalDate.of(...).toString()`. Comprobar el selector real en locale con dígitos localizados.
7. Regresiones de fallos/reintentos, progreso, doble envío, restauración, caché y reloj; suite completa, debug/lint y variante optimizada/runner. Excluir únicamente la captura de plantilla. Evidencia en `.build-outputs/phase2-2026-10-19/`.

STOP: si el cambio requiere esquema/dependencias nuevas, cambiar gestos/layout o invadir fases 3–4, detener esa parte y reportar. Preservar cambios concurrentes y no instalar ni cambiar un dispositivo. Esta fase queda local hasta nueva solicitud de commit/push.

## Verificación de fase 2

- Antes del arreglo: **4/4 regresiones fallan** al comprobar restauración de borrador, emisión de Room durante edición, navegación prematura y botón Hoy dentro del mes actual.
- Tras corregir: **18/18 pruebas enfocadas correctas**, 0 omitidas. Cubren ambos formularios, fallo/reintento, restauración durante un guardado pendiente, normalización después del éxito, bloqueo de duplicados, cancelación, caché sin observador UI y resultado tardío frente a una configuración más reciente.
- Fecha actual: reloj inyectado, conservación de selección/mes, retraso hasta medianoche en un día de 23 horas, broadcast de hora, pausa/reanudación de observación por lifecycle y cambio del énfasis de hoy en el grid.
- El selector nativo se ejecuta bajo Robolectric con locale de formato árabe; el anclaje mostrado y persistido sigue siendo ISO. No equivale a probar un teléfono configurado en árabe.
- El reintento de patrón detectó un aviso que podía cubrir el botón. Los avisos de error incluyen cierre explícito; la prueba lo cierra antes de reintentar y comprueba el cambio persistido.
- Suite completa: **109/109 correctas**, 0 fallos y 0 omitidas entre las seleccionadas. Se excluye únicamente `GreetingScreenshotTest`, que sobrescribe un PNG versionado. `compileDebugKotlin` y `assembleDebug` correctos.
- `lintDebug`: **0 errores, 14 advertencias**, sin advertencias nuevas frente a fase 1. Desaparece `DefaultLocale` del selector de anclaje; los avisos restantes corresponden a deuda ya registrada.
- `assemblePerformance` y `assemblePerformanceAndroidTest -PdeviceTestBuildType=performance`: correctos, incluida optimización R8 de ambos APKs; ejecución de Gradle terminada con código 0. No hubo instalación ni ejecución física, capturas, commit o push de esta fase.

Evidencia local ignorada: `.build-outputs/phase2-2026-10-19/{red,green-targeted,extended-targeted,extended-final,full-validation,performance-build}.log` y `lint-debug.xml`. El primer intento de repetir la prueba final no llegó a ejecutar Gradle por un límite del servicio de aprobación automática; la repetición posterior sí terminó correctamente.

Para repetir la validación, usar los mismos dos comandos de fase 1 sustituyendo el init script por `.build-outputs/phase2-2026-10-19/verify.init.gradle`. Los tests se fuerzan aunque Gradle conserve resultados anteriores. La NPE interna AWT de KSP y los avisos de APIs obsoletas siguen siendo diagnósticos del entorno/toolchain; no se declaran resueltos.

Referencias de las APIs utilizadas: [estado guardado en Compose](https://developer.android.com/develop/ui/compose/state-saving) y [repeatOnLifecycle](https://developer.android.com/reference/androidx/lifecycle/RepeatOnLifecycleKt).

**Cierre de fase 2:** F04/F06/F07/F08/F12 corregidos y verificados dentro del alcance anterior. F05 sigue parcial; fases 3–4 pendientes. Se conservan el esquema DB v6, las transacciones parciales, las dependencias y el coordinador de gestos. La restauración probada usa estado guardado bajo Robolectric, y los builds no demuestran fluidez ni comportamiento físico del dispositivo.

Entrega posterior mediante «commit y siguiente fase»: producto y regresiones en `4e1f867`; documentación en commit separado. No se solicita ni realiza push de esta entrega.

## Fase 3 — alcance y ejecución

Autorizada mediante «commit y siguiente fase», después de `d3c2f3b`. Se autoriza editar `CalendarGrid.kt`, `DayPanelSection.kt`, `CalendarLegend.kt`, `MonthYearDialog.kt`; en `MainScreen.kt` únicamente el paso del mes a la leyenda y tags/semántica para comprobar las ramas existentes. También los diez WebP `mipmap-*/ic_launcher[ _round].webp`, pruebas bajo `app/src/test`, scripts de regeneración determinista de iconos y documentación/índice/README. `ShiftCalculator.kt` solo si las nuevas pruebas demuestran un defecto dentro de configuraciones soportadas. Sin cambios DB, dependencias, Gradle, coordinador del pager, medidas, gestos o animaciones; sin añadir tablas salariales ni funciones nuevas.

1. Agregar cobertura real de rama ≥600dp, selección/cancelación y cambio de año del diálogo; cálculo antes/después del anclaje con WORK/FREE, límites del ciclo y equivalencia del grid.
2. Reproducir semántica incompleta y leyenda fuera de 2026 antes del arreglo; completar fecha/etiqueta personalizada/selección y acciones accesibles de cierre/cambio entre anclas alcanzables. Mantener la pestaña sin acción de tap.
3. Regenerar fallbacks desde los vectores vigentes, sin inventar otra identidad visual. Validar los diez recursos, dimensiones por densidad y alfa circular; conservar un script reproducible y evidencia de la corrupción previa.
4. Mostrar alcance 2026 en la leyenda del año disponible; fuera de él comunicar que no hay datos de pagos, sin presentar la ausencia como ausencia de pagos. Mantener la UI compacta y la tabla vigente intacta.
5. Suite completa forzada excluyendo solo la captura de plantilla, debug/lint y builds performance/runner. Evidencia en `.build-outputs/phase3-2026-10-19/`. Registrar API24/25, TalkBack y fluidez físicos como no verificados si no se ejecutan.

STOP: necesidad de nuevas dependencias, tablas de pagos, cambios en gestos/layout o datos de usuario; conservar evidencia y detener esa parte. No instalar APKs ni modificar dispositivos. Fase 3 queda local hasta nueva solicitud de commit; no push.

## Verificación de fase 3

- Previo al arreglo: 5 pruebas de UI ejecutadas, 1 correcta y 4 fallidas. Tres fallos reproducen F10/F11 (fecha/etiqueta, acciones visibles y alcance anual); el cuarto fue una aserción de rama ancha antes de terminar la animación. Se corrigió la sincronización del test sin modificar el pager. El primer intento anterior no compiló por usar el helper incorrecto para una lista de acciones; no se cuenta como reproducción del producto.
- Después del arreglo: **20/20 pruebas enfocadas correctas** de calendario y utils. Rama de 900dp con comparación geométrica calendario/detalle, selección y swipe funcionales; diálogo con cambio de año/selección/cancelación; cálculo WORK/FREE con oráculos independientes, offsets negativos, ciclos 1/31, año bisiesto y cambio de configuración en caché.
- Los tres tests utils con presupuestos wall-clock amplios conservan sus nombres y ahora contrastan listas de resultados esperados en llamadas repetidas. No se presentan como benchmarks ni prueba de fluidez.
- F09: los diez originales fallan en Pillow/libwebp y sharp/libvips. Los diez regenerados desde los VectorDrawable vigentes se decodifican con ambos; dimensiones 48/72/96/144/192, centro opaco y esquinas transparentes en variantes round. Una segunda regeneración con el mismo runtime produjo hashes idénticos. Inspección visual de un icono derivado, sin generar capturas de pantallas UI ni usar generación de imágenes.
- Script reproducible: `scripts/regenerate-launcher-icons.cjs`; `--check` solo decodifica/valida, sin escribir. Usa Node y sharp ya disponibles en el runtime, sin cambiar dependencias del proyecto. `ROLENDARIO_SHARP_MODULE` permite indicar la ruta al paquete instalado; sin esa variable busca `sharp` de forma normal. El conversor cubre el subconjunto de vectores vigente, no es una herramienta general de VectorDrawable.
- El formato WebP lossless con alfa tiene soporte desde API 18 según la [documentación oficial de Android](https://developer.android.google.cn/studio/write/convert-webp?hl=en), anterior a minSdk 24. Esto y la decodificación del host no equivalen a comprobar el launcher en API24/25.
- Suite completa final: **119/119 correctas**, 0 fallos y 0 omitidas entre las seleccionadas; incluye la selección de mes desde la cabecera hasta el grid y ausencia de acciones hacia anclas inexistentes. `compileDebugKotlin` y `assembleDebug` correctos.
- `lintDebug`: **0 errores y 12 advertencias**, sin nuevas frente a fase 2. Desaparecen las dos `IconDipSize` de los recursos reparados.
- `assemblePerformance` y `assemblePerformanceAndroidTest -PdeviceTestBuildType=performance`: correctos, incluida optimización R8 de ambos APKs; Gradle terminó con código 0. Persiste el diagnóstico interno KSP/AWT ya registrado, sin atribuirlo a la app ni declararlo resuelto.
- Sin instalación, TalkBack físico ni medición de FPS. La tabla de pagos no se modificó ni se certificó legalmente. Sin commit/push de fase 3.

Evidencia local ignorada en `.build-outputs/phase3-2026-10-19/`: `red-final.log`, `green-targeted.log`, `icons-before.txt`, `icons-node-before.txt`, `icons-after.txt`, `icons-repeat.txt`, `icons-pillow-after.txt` y validaciones completas. Mantener la misma exclusión de `GreetingScreenshotTest`.

Reproducción: los dos comandos de fase 1, usando `.build-outputs/phase3-2026-10-19/verify.init.gradle` para suite/lint, más `node scripts/regenerate-launcher-icons.cjs --check` con sharp disponible. Logs finales: `full-validation.log`, `performance-build.log`, `lint-debug.xml`, `icons-final-check.txt` e `icons-sha256.txt` en la carpeta anterior.

**Cierre de fase 3:** F05/F09/F10/F11 corregidos en el alcance automatizado y documentados los límites físicos. No se modificaron cálculo, tabla de pagos, DB, esquemas, dependencias, tamaños, animaciones ni coordinador de gestos. F13/F14/F15 y la consolidación de reduceMotion quedan para fase 4.

Entrega posterior mediante «commit y siguiente fase»: `a7e17e9` (iconos), `5dff0a6` (calendario/accesibilidad) y `e8cb8dd` (pruebas utils); documentación en commit separado. Sin push.
