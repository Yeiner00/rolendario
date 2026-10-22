# Plan 066: cierre de validacion de estabilidad

Fecha: 2026-10-22. Continuacion autorizada de la auditoria y de las mejoras
claras: el usuario pregunta que se puede hacer ya de lo pendiente.

## Alcance

- Revisar las diez advertencias actuales de lint. Corregir las de codigo sin
  cambiar versiones: exigir SavedStateHandle en los constructores productivos
  de MainViewModel y pasarlo explicitamente desde tests; retirar el label
  redundante y el vector sin consumidores; normalizar el Modifier del panel
  trasladando su altura por defecto a sus llamadas actuales.
- Se autorizan esas fuentes de app/src/main, sus llamadas/pruebas en app/src/test,
  AndroidManifest.xml y el recurso symbol_today.xml. Preservar el boton del plan063.
- Analizar localmente CPU, UI, RenderThread, GC y Binder de la traza integra del
  plan065. Scripts SQL y documentacion reproducible; no atribuir causalidad solo
  por coincidencia ni declarar una mejora de FPS sin comparacion equivalente.
- Ampliar el runner propio app/src/androidTestPerformance para una prueba de
  borrador en dialogo y recreacion real. Sin guardar notas, alterar datos ni
  cambiar ajustes de seguridad del telefono. Instalar solo APKs propios con -r.
- Validacion automatizada canon y evidencia local en .build-outputs/plan066/.

## STOP conditions

- Cambios ajenos no delimitables: preservar y detener esa edicion.
- Necesidad de dependencias, migracion, borrado de datos, cambio de animaciones
  o de coordinacion de gestos: detener esa ampliacion y reportar.
- Telefono bloqueado, accion denegada o captura incompleta: no certificar esa
  prueba; conservar la evidencia y continuar lo independiente.
- Ningun commit ni push en este alcance.

## Estado

Completado el alcance de validacion y diagnostico; la optimizacion comparativa
de fluidez sigue abierta.

- 193/193 pruebas correctas; debug, lint y builds optimizados correctos.
- Seis advertencias de codigo resueltas. Quedan cuatro avisos de nuevas versiones,
  sin errores; no se cambian dependencias.
- Borrador probado en Redmi API36: intento desde aviso, escritura temporal,
  recreacion real y texto conservado. Marcador nativo correcto y codigo -1.
  Sin guardar nota. Instalado APK con SHA local/instalado coincidente.
- Perfil local completo de la traza integra del plan065: seis callbacks tardios
  de meses nuevos con precarga ocupando entre 29 y 65 ms previos; panel vertical
  concentra trabajo en medida/layout y dibujo. No se modifican gestos ni se
  declara una mejora de FPS; falta comparar variantes equivalentes.
- Evidencia: docs/cierre-estabilidad-2026-10-22.md y .build-outputs/plan066/.
- Sin commit ni push.
