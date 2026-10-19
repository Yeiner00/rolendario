# Plan 038: saneamiento por fases

Fecha: 2026-10-19. Autorización: «creemos plan por fases y empecemos correcciones».
Base: auditoría 037 sobre `d059957`. Este plan sustituye las instrucciones de ejecución de 026–034 para los hallazgos reabiertos; sus registros se conservan como antecedentes.

## Fases y criterios de salida

| Fase | Hallazgos | Trabajo | Salida verificable | Estado |
|---|---|---|---|---|
| 1. Integridad y trazabilidad | F01, F02, F03; parte de F05/F12 | Migraciones por reconstrucción, guardados parciales transaccionales, inicialización sin reemplazar datos, pruebas honestas y reconciliación del índice | Regresiones que fallan antes del arreglo y pasan después; datos/esquemas preservados; suite y builds correctos | DONE (local; 91/91 y builds correctos) |
| 2. Guardado y estado | F04, F06, F07, F08; resto de F12 | Resultado de guardado, errores recuperables, borradores restaurables, fecha actual y anclaje ISO | Pruebas de fallo/reintento, restauración, hoy y locales | TODO |
| 3. Compatibilidad y cobertura | F05, F09, F10, F11 | Rama ancha/diálogo/cálculo, iconos válidos, semántica y alcance anual de pagos | Pruebas funcionales y decodificación; verificaciones físicas documentadas aparte | TODO |
| 4. Poda y estructura | F13, F14, F15 | Eliminar rutas/recursos/plantillas sin uso, separar formularios, consolidar catálogo/helpers/documentación | Búsqueda de consumidores, suite/build/lint; mismas funciones y gestos | TODO |

Esta primera entrega ejecuta la fase 1. Cada fase registra rutas, verificación y límites antes de cerrarse. No marcar las fases futuras DONE por haber escrito el plan.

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
