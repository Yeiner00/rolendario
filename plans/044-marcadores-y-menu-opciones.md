# Plan 044: marcador cuadrado y menú de opciones

Publicación autorizada posteriormente: «commit y push de los cambios» (2026-10-20).

Fecha: 2026-10-20. Estado: DONE (código y validación; instalación pendiente de dispositivo).
Autorización: hacer el marcador de notas igual al cuadrado de pago, sin borde;
sustituir la tuerca por tres puntos verticales con la opción «Configuración».

## Alcance autorizado

- `CalendarGrid.kt`: misma geometría del marcador de pago (6 dp, esquina 1 dp),
  sin contorno; conservar violeta, posición, tags y lógica de notas.
- `MainScreen.kt`: menú Material 3 anclado al botón de tres puntos, con una sola
  opción Configuración; cierre al elegir, volver o tocar fuera y navegación vigente.
- Recurso vectorial `symbol_more_vert.xml` de la familia Material Symbols local;
  procedencia en `docs/material-symbols.md`. Reutilizar la tuerca dentro del menú.
- Pruebas de navegación/gestos/menú y adaptación del runner físico para abrir
  opciones antes de Configuración. Conservar nombres y tags; `settings_button`
  sigue representando la entrada a Configuración y el disparador usa un tag nuevo.
- README, índice y este plan. Sin DB, dependencias, Gradle ni cambios de gestos.
- Validar suite completa, compile/assemble/lint y performance/runner. Instalar con
  `adb install -r` para continuar la revisión visual si el teléfono está disponible.
  Esta revisión queda local sin commit ni push, no solicitados para estos cambios.

## STOP conditions

- Cambios ajenos concurrentes no delimitables: preservar y detener esa edición.
- Necesidad de DB, dependencias o cambios de gestos: detener esa ampliación.
- Pruebas fallidas: resolver antes de entregar o instalar.
- Fallo de dispositivo/entorno: parar esa validación y reportar sin modificar
  seguridad ni datos. No inyectar pulsaciones ADB ya rechazadas por el teléfono.

## Resultado

- Nota como cuadrado violeta de 6 dp y radio de 1 dp, sin borde: misma geometría
  que pago, conservando su ubicación y lógica.
- Icono local `more_vert` de Google Material Symbols, del mismo commit/familia
  documentados. Menú con «Configuración»; cierra al elegir o usar Atrás y mantiene
  la navegación, el borrador de ajustes y el mes/día seleccionados.
- `settings_button` identifica la opción del menú; `more_options_button` identifica
  el disparador. Adaptados tests y runner nativo. El runner usa la acción real de
  accesibilidad para la opción en su ventana popup, fuera de las ventanas medidas.
- Primera prueba enfocada: 9/11; dos fallos de sincronización/inyección del test.
  Se espera el frame del popup con el reloj manual y se usa Espresso.pressBack
  para enviar Atrás a la ventana Android. Repetición: **10/10**, incluidos cierre
  del menú, doble selección, restauración y entrada durante animación del mes.
- Validación canónica completa: **150/150**, 0 fallos, 0 omitidas. Compile/assemble
  debug, lint y builds performance/runner correctos. Lint: **0 errores, 6 avisos**
  preexistentes. Persiste el diagnóstico KSP/AWT sin fallo del build.
- APK optimizado SHA-256:
  `336d57f340f356686eccc26fa0a712341d70466a60838df69738e09b1d7febf4`.
  Evidencia ignorada: `.build-outputs/plan044-validation.log` y
  `.build-outputs/plan044/final/`.
- Instalación/revisión física pendientes: dos consultas ADB sin dispositivos;
  no se instaló ni se ejecutó el runner. Sin capturas, cambios de seguridad,
  commit o push. Se conserva el archivo histórico ajeno sin modificar.
