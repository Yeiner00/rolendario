# Plan 025: medir y corregir lag real de ambos gestos

Estado: IN PROGRESS. Parte de c696aa8. El usuario sigue viendo lag en teléfono y exige panel solo por deslizamiento.

## Alcance

- `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/proguard-test-rules.pro`, `app/src/performance/AndroidManifest.xml`: variante performance no depurable, optimizada con R8 y firmada localmente con la clave debug para actualizar sin borrar datos. Sin nuevas dependencias.
- `app/src/main/res/xml/{backup_rules,data_extraction_rules}.xml`: retirar únicamente exclusiones inválidas que bloquean lint de release; conservar exactamente la lista de preferencias y DB incluidas. No cambiar datos ni ampliar el backup.
- `app/src/main/java/com/example/ui/screens/{MainScreen,CalendarGrid,DayPanelSection,DayDetailPanel}.kt` y helpers de calendario: reducir trabajo de render/medición demostrado; quitar clic de apertura del panel. Conservar navegación, días/turnos/feriados, accesibilidad, animación 150/400 ms y sincronización del plan 024.
- Pruebas UI locales/instrumentadas, helpers de medición en `scripts/`, este plan e índice. Artefactos temporales solo en `.build-outputs/` (ignorado); lectura puntual de APK/reportes propios generados para validación, no exploración de cachés.
- README: instalación optimizada y reproducción de mediciones; release también habilita R8 para no distribuir builds sin optimizar.
- Instalar por ADB en el mismo teléfono ya autorizado, con `install -r`, conservando datos. No publicar ni hacer push automáticamente.

## Pasos

1. Medir el APK instalado con gestos repetibles, capturar gfxinfo/framestats de la app y geometría UI sin capturas de imagen.
2. Comparar código actual en variante optimizada antes de modificar su renderizado. El APK instalado anteriormente era debug; no representa rendimiento de distribución.
3. Eliminar clic del panel. Si persiste coste en layout, estabilizar tamaños internos para que el arrastre no remida texto/celdas cada píxel. Si el coste horizontal se concentra al estrenar página, medir precarga acotada o simplificación de nodos.
4. Repetir medición equivalente después de cada cambio; conservar cambios que reduzcan coste sin romper gestos/visibilidad. Registrar límites y dispositivo.
5. Suite local, compileDebugKotlin, assembleDebug, assemblePerformance, smoke de configuración y APK optimizado instalado.

## STOP

- Sin dispositivo operativo: continuar build, eliminación del botón y pruebas; no afirmar mejora medida en teléfono ni cambiar precarga especulativamente.
- Conflicto de firma: no desinstalar ni borrar datos, reportar bloqueo.
- Necesidad de esquema/datos/dependencias nuevas o conflicto con cambios concurrentes: parar ese cambio y reportar.
- No cambiar globalmente refresco, animaciones, ahorro de batería o configuración del teléfono para simular mejora.
- Si un cambio de renderizado regresa comportamiento o métricas, corregirlo o revertir únicamente ese cambio.

## Resultados

- Pendientes.
