# Plan 041: detalle visible durante el arrastre

Fecha: 2026-10-19. Solicitud: al subir el panel oculto sin soltar el dedo faltan la fecha y Trabajo/Libre; aparecen de golpe al liberar.

## Alcance autorizado

- Corregir exclusivamente la selección de contenido en `app/src/main/java/com/example/ui/screens/DayPanelSection.kt`. El detalle debe estar presente desde que la altura supera la pestaña oculta, sin esperar al ancla asentada ni al punto medio del recorrido.
- Añadir regresiones en `app/src/test/java/com/example/ui/screens/DayPanelGesturePerformanceTest.kt`: gesto mantenido con Trabajo/Libre, regreso a oculto y coste de composición durante la apertura.
- Mantener alturas, tags, acciones accesibles, umbrales y snap de 150 ms; conservar la lectura continua del offset en layout. La visibilidad puede observar un booleano derivado que cambie solo al entrar/salir de oculto.
- Actualizar este plan y `plans/README.md`. Sin cambios en DB, datos, dependencias, Gradle, navegación ni medidor; sin commit, push o instalación por esta solicitud.

## Ejecución y salida

1. Reproducir el defecto con pruebas de toque que mantengan el dedo apoyado; comprobar fecha y estado antes de soltar, incluso antes del punto medio hacia Normal.
2. Sustituir la condición basada en `settledValue` para el contenido por la altura real, con fallback coherente antes de inicializar las anclas.
3. Verificar que el contenido sigue presente al soltar y que los siguientes píxeles de arrastre no provocan recomposición.
4. Ejecutar regresiones de panel/calendario, suite completa, compile/assemble/lint y builds optimizados mediante el validador existente. Guardar evidencia en `.build-outputs/plan041/` y declarar por separado cualquier límite físico.

## STOP

- Cambio concurrente ajeno no delimitable en un archivo objetivo: conservar y detener esa edición.
- Necesidad de cambiar DB/datos, dependencias o comportamiento de navegación: detener esa ampliación.
- Regresión de gestos, scroll, accesibilidad o recomposición por píxel: resolver antes de cerrar; no relajar pruebas ni renombrar tags.
- Fallo de entorno: conservar evidencia y detener la verificación afectada; no afirmar validación física sin ejecución en dispositivo.

## Estado

DONE. Causa confirmada en código: la rama de contenido dependía de `settledValue == Hidden`, que continúa en Hidden durante el gesto de apertura.

## Registro de verificación

- Antes del arreglo: **9 pruebas, 5 correctas y 4 fallos esperados**. Dos reproducen fecha/estado ausentes con el dedo apoyado antes del punto medio; otra reproduce el detalle retenido al volver a oculto durante el gesto; la cuarta confirma que ni siquiera existe la tarjeta durante la apertura. Evidencia: `.build-outputs/plan041/red.log`.
- Corrección: `derivedStateOf` calcula si la altura real supera Hidden; cambia la rama de contenido al cruzar ese límite. Las lecturas continuas que redimensionan el panel permanecen en layout y los tags/acciones siguen usando las anclas asentadas.
- Después: **21/21** regresiones seleccionadas de panel/calendario correctas. Incluyen Trabajo/Libre antes y después de soltar, retorno a oculto antes de liberar y ausencia de recomposición por píxel tras aparecer el contenido. Evidencia: `.build-outputs/plan041/green-targeted.log`.
- Suite completa: **130/130**, 0 fallos/omitidas y sin exclusiones (126 anteriores + 4 nuevas). Compilación Kotlin, assemble debug y lint correctos: 0 errores y los cuatro avisos anteriores (`RedundantLabel`, dos `GradleDependency`, `ModifierParameter`). Ambos APKs optimizados y runner compilan con R8 correctamente. Validador canónico con código final 0: suite/debug/lint en 1m59s y optimizados en 2m44s. Evidencia: `.build-outputs/plan041/final/{full-validation.log,performance-build.log,lint-debug.xml}`. `git diff --check` correcto.
- El primer intento restringido no pudo abrir el lock de la caché global de Gradle; se resolvió usando la ejecución local autorizada fuera del sandbox. Un segundo intento no recibió la propiedad de evidencia por el tratamiento de un argumento sin comillas en PowerShell; se corrigió el comando sin cambiar configuración. Se observó el diagnóstico interno KSP/AWT preexistente, sin impedir las comprobaciones posteriores.
- Sin instalación ni comprobación visual física por esta solicitud; las pruebas de gesto mantenido se ejecutan con Compose/Robolectric. No se afirma una mejora de FPS ni validación visual en teléfono.

## Instalación posterior

La solicitud posterior «pero no lo ha instalado para verlo» autoriza actualizar la app en el teléfono conectado mediante `adb install -r`, conservando los datos, y abrirla para la comprobación del usuario. Sustituye únicamente el límite de instalación anterior; no autoriza commit ni push. Si hay rechazo de instalación o firma incompatible, detener sin desinstalar ni borrar datos.

- Redmi `25062RN2DL` conectado y despierto. `install -r`: **Success**; apertura de `MainActivity`: **Status: ok**. Sin desinstalar ni borrar datos.
- SHA256 del `base.apk` instalado coincide con el APK optimizado validado: `35350c6732fd1f2ed49369626f9aa498a96beb75b9c97d7671cce4a96b7d846d`. Evidencia en `.build-outputs/plan041/{install.txt,launch.txt,installed-apk-sha256.txt}`.
- App abierta para la comprobación visual del usuario; esta instalación no constituye una comprobación física del gesto mantenido ni una medición de FPS.

## Entrega

La solicitud posterior «commit» autoriza commitear exclusivamente la corrección, sus regresiones, este plan y su entrada en el índice. Sin push. El archivo histórico ajeno de `docs/superpowers/` se conserva fuera de la entrega.
