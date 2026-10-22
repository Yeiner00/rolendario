# Actualización acotada de dependencias — 2026-10-22

Plan 069. Solicitada la actualización de los cuatro avisos originales y,
posteriormente, la instalación incluyendo el ajuste visual de la otra sesión.

## Cambios

| Biblioteca del catálogo | Antes | Después |
|---|---|---|
| AndroidX Core KTX | 1.18.0 | 1.19.1 |
| Compose BOM | 2026.08.00 | 2026.09.00 |
| AndroidX Test Core | 1.6.1 | 1.7.0 |
| AndroidX Test Runner | 1.6.2 | 1.7.0 |

Únicamente cuatro valores del catálogo cambiaron en esta tarea. Los 126 archivos
de fuentes coinciden por SHA-256 con el estado inicial, incluido el contorno de
0,45 dp de 068. Se preservan los cambios locales de auditoría y las demás sesiones.
Sin cambios de toolchain, SDK, base de datos v7, lógica o configuración del usuario.

El grafo resuelto confirma Core 1.19.1 y Compose Foundation/UI/Runtime 1.12.1.
Material 3 permanece en 1.4.0: cambiar el BOM no cambia todas sus bibliotecas.
Test Core y Runner resuelven 1.7.0 en las configuraciones de pruebas JVM y Android.
El runner nativo de rendimiento mantiene su aislamiento de AndroidX/desugaring.

## Compatibilidad y validación automatizada

- Validación canónica completa, con resolución en línea de artefactos oficiales:
  **195/195 pruebas correctas, 0 fallos y 0 omitidas**.
- Compilación Kotlin, APK debug y lint correctos. APK optimizado y runner nativo
  compilados correctamente con R8. APK androidTest debug también compilado para
  comprobar la configuración que incluye Test Runner 1.7.0.
- Lint: **0 errores y 6 avisos de versiones**. Desaparecen los cuatro avisos
  originales. La consulta en línea detecta otros tres componentes actualizables:
  Room 2.8.4 → 2.8.5 (cuatro avisos: compiler, ktx, runtime y testing), Kotlin
  Compose plugin 2.4.10 → 2.4.21 y Robolectric 4.16.1 → 4.17.
  Estos componentes quedan fuera del alcance acordado; no se silencian avisos.
- Persiste el diagnóstico interno KSP/AWT ya registrado en validaciones anteriores;
  los procesos de Gradle terminan con código 0. No se declara corregido por esta tarea.

Reproducción: `scripts/Validate-Project.ps1 -IncludePerformance -OutputDirectory
.build-outputs/plan069/validation`; sin `-Offline` para descargar versiones nuevas.
Compilación adicional: `gradlew.bat :app:assembleDebugAndroidTest`.

Evidencia local ignorada: `.build-outputs/plan069/validation/`,
`test-runner-build.log`, `dependencies-before.log`, `dependencies-after.json`,
`source-hashes-before.json`, `source-verification.json` y `apk-hashes.json`.
El init script local `resolve.init.gradle` registra las versiones efectivas de
debugRuntimeClasspath, debugUnitTestRuntimeClasspath y debugAndroidTestRuntimeClasspath.

## Dispositivo

Redmi 25062RN2DL, Android API 36. App y runner instalados mediante `adb install -r`,
ambos con resultado Success. Inicio de MainActivity correcto.

APK optimizado local SHA-256:
`70b270252d1d7cbd62d212c5b8043c863874b93e53f735f4c60dd9e5f4ed6ac3`.

- SHA del APK instalado idéntico al local. Actualización sobre la instalación
  original del 2026-05-24, conservando datos mediante `-r`; sin borrado de datos.
- **30 gestos verificados** (6 visitas a meses nuevos, 12 desplazamientos
  repetidos y 12 movimientos verticales) y **3 regresos desde ajustes** con mes
  estable y desplazamiento posterior correcto. Resultado nativo `-1` y marcador
  `Verified gestures completed`.
- Borrador temporal recuperado tras recrear Activity, partiendo de una intención
  de aviso. Resultado nativo `-1`, `draftSurvived=true` y `noteSaved=false`.
  No se guardó ninguna nota de prueba.
- Traza `20261022-181908`: tres ventanas completas; seis comprobaciones de
  integridad correctas, sin pérdidas de datos ni fotogramas sin predicción.
- Análisis local: p95 de UI vertical 8,993 ms y medida/layout acumulados
  2154,055 ms. En esta captura no aparecen etiquetas Dropped Frame en las
  ventanas, pero persisten App Deadline Missed y Buffer Stuffing. No equivale
  a demostrar ausencia de tirones; no se hizo una comparación intercalada de
  dependencias anteriores/nuevas. Los deadlines FrameMetrics del fabricante
  siguen siendo sospechosos y no se usan para calcular cumplimiento ni FPS.
- App abierta al terminar, MainActivity reanudada y cero líneas AndroidRuntime
  de error en el proceso activo durante la comprobación final.

Evidencia: `.build-outputs/plan069/{install-app.log,install-runner.log,
device-gestures.log,device-draft.log,installed-sha.json,package-before.txt,
package-after.txt,active-activity.txt,runtime-status.json,profile.csv}` y
`.build-outputs/bench-036/20261022-181908/trace-validation.csv`.
La comprobación física cubre el Redmi/API 36; no sustituye pruebas en otros
dispositivos o versiones de Android.

## Alcance de la conclusión

La actualización tiene cobertura funcional y de compatibilidad automatizada.
No se atribuye una mejora de FPS a estas versiones. Las notas oficiales de
[Core](https://developer.android.com/jetpack/androidx/releases/core#1.19.1),
[AndroidX Test](https://developer.android.com/jetpack/androidx/releases/test) y
[Compose Runtime](https://developer.android.com/jetpack/androidx/releases/compose-runtime#1.12.1)
no justifican prometer una aceleración visible de Rolendario. Runtime 1.12.1 se
publicó sin cambios respecto de 1.12.0.

La validación inicial terminó sin commit ni push. Posteriormente el usuario
autorizó guardar y publicar todo lo pendiente de 063–069; el alcance de esa
entrega queda registrado en el plan 069.
