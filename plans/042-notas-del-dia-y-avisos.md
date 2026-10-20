# Plan 042: notas del día y avisos opcionales

Fecha: 2026-10-20. Estado: DONE (implementación, validación automatizada e instalación;
comprobación táctil y avisos físicos pendientes de la prueba del usuario).
Autorización: sustituir la franja Trabajo/Libre del detalle por «+» para guardar
anotaciones de días pasados o futuros; elegir por nota si lleva aviso con hora.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/{DayDetailPanel,DayPanelSection,MainScreen}.kt`
  y nuevos formularios de notas: listado, alta, edición y borrado confirmado.
- Nuevos entidad/DAO/repositorio de notas y controlador de estado; `AppDatabase.kt`,
  migración manual 6→7 aditiva y esquema exportado v7. Conservar configuración existente.
- Avisos locales opcionales mediante AlarmManager, receptor y permisos en manifest;
  reprogramación tras reinicio/cambio de hora, cancelación al editar/borrar y apertura
  del día desde la notificación en `MainActivity.kt`/`MainViewModel.kt`.
- Pruebas de persistencia/migración, formularios, errores y avisos bajo `app/src/test`.
  Adaptar las aserciones de la franja retirada sin renombrar tests/tags existentes.
- Recursos vectoriales locales, README, AGENTS (solo versión DB), este plan e índice.
  No se requieren dependencias, cambios Gradle ni servicios externos.
- Generar APK e instalar con `adb install -r` si hay dispositivo disponible para probar,
  conservando datos. No commit ni push.

## Ejecución

1. Persistir varias notas por fecha ISO con texto y hora opcional. Separar de las
   antiguas tablas/funciones de eventos retiradas; sin recurrencias ni sincronización.
2. Reemplazar la franja redundante por acción «+ Agregar detalle», conservar fecha,
   feriados/pagos y gestos. Borrador restaurable y errores recuperables sin falso éxito.
3. Aviso futuro opcional; solicitar permiso de notificaciones solo al activarlo.
   No pedir permisos de alarma exacta; explicar en el formulario que Android puede
   retrasar el aviso. Revalidar fecha/hora al guardar y al recibir/reprogramar.
4. Validar suite completa, compile/assemble/lint debug y variantes performance/runner
   con `scripts/Validate-Project.ps1 -Offline -IncludePerformance`.
5. Revisar diff y documentar evidencia y límites físicos.

## STOP conditions

- Cambio concurrente ajeno no delimitable en un objetivo: conservarlo y detener esa edición.
- Migración que pierda configuración/datos: detener entrega hasta corregir la prueba.
- Necesidad de dependencias o funciones retiradas fuera de las notas pedidas: parar
  esa ampliación y reportar.
- Fallo de entorno o dispositivo: conservar evidencia, parar esa validación y reportar
  sin afirmar instalación o comprobación física.

## Resultado y evidencia

- Sustituida la franja Trabajo/Libre por «+ Agregar detalle» en ambas disposiciones.
  Varias notas por fecha, edición, borrado confirmado y aviso futuro opcional con hora.
- Room v7 con migración manual aditiva 6→7. Prueba de actualización desde v6 y
  reapertura conserva notas, patrón y etiquetas; las cadenas desde v4/v5 también
  abren y validan con Room. Sin dependencias nuevas ni cambios Gradle.
- Suite canónica: **147/147**, 0 fallos, 0 omitidas. Debug/compile/lint y builds
  performance/runner correctos. Lint: **0 errores, 6 advertencias** en reglas y
  declaraciones preexistentes (label/Modifier y versiones de dependencias).
- Las cinco pruebas del formulario cubren borrador restaurado, fallo/reintento,
  duplicados, confirmación de borrado, hora nativa, rechazo de hora pasada y el
  recorrido del calendario contra Room. El diálogo usa ancho explícito derivado
  de la ventana para evitar el ciclo de medición y el encogimiento encontrados.
- Pruebas de avisos: reemplazo/cancelación independiente, entrega única, permiso
  denegado, token antiguo, nota borrada, aviso aún no vencido y apertura de fecha.
  Reinicio/cambios de hora recuperan pendientes, incluidos los vencidos sin entregar.
- El intento auxiliar con SDK 32 se detuvo al esperar un artefacto no cacheado;
  la prueba de hora se ejecutó en SDK 36 con permiso concedido. No se afirma
  compatibilidad física comprobada en API 24/25 ni ejecución del runner físico.
- APK optimizado instalado con `adb install -r`: **Success**, teléfono `f0f8c874`.
  Hash local e instalado coinciden:
  `8ccafab54cfa92d489745fb8b3938f2947e9793b0a36cc01e41cf7748418e747`.
  Arranque COLD correcto y sin FATAL EXCEPTION en el buffer crash del PID de la app.
- Jerarquía del teléfono encendido/desbloqueado confirma `day_detail_panel` y
  `add_day_note`. STOP aplicado a la interacción física: el dispositivo rechazó
  `input tap` por falta de `INJECT_EVENTS`. No se cambiaron ajustes de seguridad.
  El formulario y la entrega de un aviso real quedan para comprobación manual.
- Evidencias ignoradas: `.build-outputs/plan042/{final/,focused.log,dialog-final.log}`
  y `.build-outputs/plan042-validation.log`. Persiste el diagnóstico interno KSP/AWT;
  los procesos de compilación terminaron con éxito. Sin capturas, datos de prueba
  persistidos en el dispositivo, commit ni push. Archivo histórico ajeno preservado.

## Entrega posterior

La petición del 2026-10-20 de aplicar ajustes visuales, hacer commit e instalar
autoriza la entrega local de esta función junto con 043. El cierre anterior
documenta su primera instalación; los ajustes y su nueva validación se registran
en el plan 043. Sin push.
