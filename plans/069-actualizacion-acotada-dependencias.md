# Plan 069: actualización acotada de cuatro dependencias

Fecha: 2026-10-22. Autorización: «podemos actualizar eso de forma segura?»
tras explicar los cuatro avisos de versiones pendientes.

## Alcance autorizado

- `gradle/libs.versions.toml`: Core KTX 1.18.0 → 1.19.1, Compose BOM
  2026.08.00 → 2026.09.00, Test Core 1.6.1 → 1.7.0 y Runner 1.6.2 → 1.7.0.
- Mantener toolchain, SDK, Room, esquema v7, lógica, gestos y apariencia.
  Preservar íntegros los cambios locales de 063–068 y de otros trabajos.
- Registrar catálogo inicial, hashes de fuentes y dependencias resueltas antes
  y después bajo `.build-outputs/plan069/`. Revisar las versiones efectivas:
  una subida de BOM no garantiza que cambie cada biblioteca transitiva.
- Resolver artefactos oficiales y ejecutar la validación canónica completa,
  con las 195 pruebas sin exclusiones, lint, APK debug, optimizado y runner.
  Compilar también androidTest debug para comprobar el Runner actualizado.
- Documentar resultado y límites en `docs/actualizacion-dependencias-2026-10-22.md`,
  este plan y `plans/README.md`. Sin nuevas pruebas que dupliquen la suite.
- Autorización posterior: «instalar con el ajuste visual de la otra sesion».
  Incluir el contorno de 0,45 dp ya aplicado en 068, instalar con `adb install -r`
  conservando datos y verificar SHA del APK instalado, recorridos físicos y
  recuperación del borrador. Capturar FrameTimeline si el teléfono está listo.
  Sin commit ni push; sin atribuir mejoras de FPS a una actualización no medida.

## STOP conditions

- Incompatibilidad que exija cambiar toolchain/SDK, datos o lógica de producto:
  retirar la versión afectada, conservar evidencia y reportar el bloqueo.
- Regresión de pruebas o compilación atribuible a una subida: aislar y retirar
  esa subida antes de cerrar; no excluir tests ni rebajar sus aserciones.
- Cambios concurrentes en archivos propios: preservar y detener esa edición.
- Artefactos oficiales no disponibles: no sustituir repositorios ni certificados;
  conservar las versiones anteriores de la parte que no se pueda validar.

## Estado

DONE. Cuatro valores actualizados y versiones efectivas comprobadas. Los 126
archivos de fuentes conservan sus hashes iniciales, incluido el contorno 0,45 dp.

- 195/195 pruebas sin fallos ni omitidas; debug, lint, optimizado y ambos APKs
  de pruebas (nativo performance y AndroidX debug) compilados correctamente.
- Lint sin errores. Los cuatro avisos originales desaparecen; la consulta en
  línea encuentra seis avisos de otros tres componentes (Room/Kotlin/Robolectric),
  documentados fuera de este alcance.
- App y runner instalados con `-r`; SHA del APK instalado coincide con el validado:
  `70b270252d1d7cbd62d212c5b8043c863874b93e53f735f4c60dd9e5f4ed6ac3`.
- Redmi: 30 gestos, tres regresos de ajustes y borrador recreado correctos;
  ninguna nota de prueba guardada. Traza 20261022-181908 íntegra en los seis
  criterios. App abierta al terminar y sin errores AndroidRuntime del proceso.
- Sin mejora de FPS atribuida a estas versiones; sin commit ni push.

Detalle y evidencia en `docs/actualizacion-dependencias-2026-10-22.md` y
`.build-outputs/plan069/` (ignorado).

## Publicación posterior

El usuario solicita «commit y push de todo lo pendiente por guardar». Esta
autorización posterior incluye los cambios acumulados de 063–069 y reemplaza
sus límites iniciales de entrega local. Se organizan en commits de estabilidad,
interfaz, herramientas de medición, dependencias y documentación.
Los 126 archivos de fuentes coinciden por SHA-256 con la validación de 069 al
iniciar la publicación. Se autoriza retirar únicamente líneas vacías redundantes
al final de los nuevos tests/scripts si `git diff --cached --check` las detecta,
comprobando que reconstruir el salto eliminado reproduce el contenido anterior
y, para las fuentes de app, su hash validado. No se repiten
las pruebas por crear commits o retirar esos saltos sin contenido.
Se retiró una línea vacía final en DatabaseAccessRegressionTest.kt,
CalendarRestorationRegressionTest.kt y calendar-cpu-profile.sql; sin cambiar
aserciones ni consultas. APKs, trazas, logs y claves quedan fuera del repositorio.
Comprobar coincidencia de HEAD y origin/main tras el push.

Commits de implementación de la entrega:

- `bf8bdf9`: estabilidad, restauración y persistencia.
- `5227709`: calendario, lista de notas y ajustes visuales.
- `dbd2ee4`: comprobación física del borrador y herramientas de medición.
- `95d17f4`: las cuatro actualizaciones de dependencias.

La documentación y el índice se entregan en el quinto commit.
