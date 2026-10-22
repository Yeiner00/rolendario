# Plan 067: optimizacion medida del calendario

Fecha: 2026-10-22. Autorizacion: «adelante entonces» tras localizar precarga de
meses y medida/dibujo del panel como objetivos del perfil 066.

## Alcance

- Conservar una copia exacta del APK y fuentes iniciales para comparacion.
- Medir referencia y candidato con el mismo runner, dispositivo, recorrido y
  configuracion Perfetto. Registrar temperaturas, identidad APK, integridad de
  traza y resultados funcionales; no usar FrameMetrics con deadline sospechoso.
- Se autoriza editar CalendarGrid.kt y helpers/pruebas de calendario para
  evitar medir filas completamente fuera del recorte. Conservar las 42 celdas
  compuestas y sus keys, posiciones/tamanos visibles, seleccion, marcadores,
  accesibilidad, gesto continuo y duraciones 150/400 ms.
- Se autoriza simplificar trabajo redundante en la creacion del mes y sus
  celdas, limitado a CalendarGrid.kt y helpers de datos ya usados por el grid,
  con evidencia previa y posterior. MainScreen.kt solo si una API publica de
  precarga permite un experimento acotado; no cambiar el coordinador del pager.
- Prueba que mida filas medidas y compruebe continuidad/identidad; conservar
  regresiones de transicion, seleccion y restauracion. Validacion canon completa.
- Se autoriza ampliar scripts SQL y runner propio androidTestPerformance para
  fijar recorridos comparables o anadir diagnostico, sin persistir datos ficticios.
- Instalar APKs propios con -r en el telefono ofrecido y dejar la variante final.
- Descartar experimentos sin beneficio reproducible o con regresion; documentar
  limites. Sin dependencias, DB, versiones, configuracion ni datos del usuario.
- Segundo candidato autorizado dentro de la mejora del panel: DayDetailPanel.kt
  puede omitir LazyColumn cuando no hay notas, feriado, pago, carga ni error.
  Conservar estado de scroll, tag, medidas y arrastre desde el espacio vacio;
  probar ese gesto y conservar las pruebas de volumen/cabecera del plan065.

## STOP conditions

- Cambio ajeno no delimitable: preservar y detener esa edicion.
- Regresion funcional/visual: corregir o retirar el experimento antes de cerrar.
- APIs internas/reflexion o reescritura de gestos necesarias: detener esa via;
  continuar alternativas con API publica.
- Dispositivo no disponible/bloqueado o traza incompleta: no certificar ese
  resultado; conservar evidencia y continuar lo independiente.
- No commit ni push solicitados.

## Estado

DONE en optimizacion acotada y comparacion. Candidato C instalado y abierto;
no se declara mejora global de FPS ni eliminacion de todos los retrasos.

- Referencia A: APK exacto de 066, SHA aeab438a...6d273e. Cuatro capturas completas
  A1/A2/A3/A4 con el mismo runner instalado. Todas verifican 30 gestos, tres
  regresos desde ajustes y trazas integras.
- Primer ensayo B: omitir medida de filas recortadas y resolver nombres de meses
  una vez por mes. Dos capturas completas B1/B2. La cola lenta de precarga no
  mejora de forma consistente: se retira la optimizacion de nombres localizada.
- Candidato C: solo medida de filas visibles y omitir LazyColumn en dias vacios.
  Sin cambios del pager, animaciones, celdas o contenido visible.
- 195/195 pruebas, sin exclusiones/omitidas; debug/lint y builds optimizados
  correctos. Lint sigue en cuatro avisos de versiones y cero errores.
- El test de medida falla antes en la fila oculta; despues demuestra continuidad
  e identidad sin medirla. Su primera asercion de retorno suponia re-medicion de
  todas las filas: se corrige para admitir reutilizacion de medidas validas.
- El nuevo test de gesto desde un dia vacio conserva seleccion y restaura el mes.
- C instalado con -r y SHA local/instalado coincidente:
  ebc32e74463513b751a2e28df15602ba6ee86427c07749c8601c1afbcc9b5988.
- A5 no arranca porque el telefono esta dormido/bloqueado; no es una captura
  valida ni se cuenta entre resultados. El usuario pide mantener despierto por
  USB, pero Android deniega WRITE_SECURE_SETTINGS y el servicio de energia no
  aplica el cambio (valor original/final 0). El runner mantiene su propia ventana
  despierta durante los recorridos. Ajuste original y final 0, sin cambio aplicado.
- Tras el desbloqueo: C1/A6/C2 completan 30 gestos y tres regresos cada una con
  trazas integras. Nueve capturas validas en total: 270 gestos medidos/27 regresos.
- C1/C2: medida acumulada vertical 2146.991/2145.867 ms frente a A6=2238.816 ms
  (4.10/4.15% menos; normalizado por superficies 3.96/3.57%). Ahorro pequeno;
  p95 UI 9.170/8.899 frente a 9.120 ms: sin mejora consistente de la cola lenta.
- La precarga sigue en aproximadamente 60-65 ms en estos tres ensayos; no se da
  por corregida ni se modifica con APIs internas. Se retira el ensayo de nombres
  y se conservan las reducciones deterministas de trabajo sin cambios visibles.
- Borrador del APK final recreado correctamente en Redmi, sin guardar nota.
  SHA instalado correcto, app abierta y log AndroidRuntime final sin errores.
- Una reinstalacion cancelada por el telefono se reintenta tras autorizacion
  expresa y aceptacion del usuario. No hay instalacion pendiente.
- Sin commit ni push. Fuentes iguales a las de la suite 195/195 y builds finales.
- Evidencia: docs/optimizacion-calendario-2026-10-22.md y .build-outputs/plan067/.
