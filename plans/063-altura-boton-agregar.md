# Plan 063: altura de Agregar acorde con las tarjetas

Fecha: 2026-10-21. Solicitud: reducir la altura del botón Agregar para que tenga
la misma proporción que las tarjetas de pago, feriado y notas; instalar la prueba.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/DayDetailPanel.kt`, solo el botón
  Agregar: primera prueba de 44 dp como las tarjetas; tras solicitar hacerlo aún
  menos alto, mínimo visible de 36 dp, contenido de 20 dp y relleno vertical de
  6 dp. Con fuente ampliada puede crecer para conservar las letras completas.
- Conservar el área de toque de al menos 48 dp mediante el comportamiento
  mínimo interactivo de Material; sin imponer 48 dp a la superficie de color.
- `plans/README.md` y este plan. Sin cambiar fecha, tarjetas, colores, datos,
  recursos, gestos ni la tipografía global.
- `DayDetailHeaderTest.kt`: distinguir la altura visible del área táctil real;
  comprobar el mínimo de 48 dp en los límites de toque, conservando el resto
  de aserciones de texto completo, centrado, separación y callbacks.

## Verificación y entrega

- Ejecutar las pruebas existentes de cabecera del detalle, notas y gestos,
  incluyendo fuente ampliada, área táctil, scroll y transferencia al panel.
- Compilar el APK optimizado, verificar firma/identidad/SHA e instalar con
  `adb install -r`, conservando datos. Abrir y verificar la actividad activa.
- Cambio local para revisión del usuario, sin commit ni push nuevos solicitados.

## STOP conditions

- Cambios concurrentes no delimitables: conservarlos y detener esa edición.
- Recortes, solapamientos o pérdida del área táctil: corregir antes de instalar.
- Necesidad de DB, dependencias, recursos o gestos: detener esa ampliación.
- Teléfono ausente o instalación rechazada: conservar APK y reportar, sin borrar
  datos ni desinstalar para forzar la actualización.

## Estado

DONE. Segunda prueba de 36 dp por solicitud posterior «hacerle menos alto».
Se conservan el área táctil, texto, anchura, colores y posición. APK optimizado
instalado con `adb install -r`, firma e identidad comprobadas; SHA local e instalado
coinciden y Android confirma apertura y actividad activa. Datos conservados.

- Segunda prueba: **15/15** de cabecera/notas/ventana correctas. La aserción
  histórica medía el fondo visible (39 dp con fuente 1,3); se comprueba ahora
  el área táctil real de 48 dp con `assertTouchHeightIsEqualTo`, manteniendo
  nombres, callbacks y todas las comprobaciones de texto, centrado y scroll.
- Evidencia de esta revisión en `.build-outputs/plan063/v2/`.

Primera prueba completada: línea de 20 dp y relleno vertical de 12 dp, 44 dp visibles con
la fuente normal del teléfono. Se retira la altura mínima impuesta al fondo y
se conserva el mínimo interactivo de Material; fecha, colores y tarjetas intactos.

- Kotlin y las **24/24** pruebas existentes de cabecera/notas/ventana/gestos
  correctas, sin fallos ni omitidas. Incluyen fuente ampliada, toque >=48 dp,
  cabecera fija, edición y transferencia de scroll durante el gesto.
- APK optimizado compilado, firma e identidad verificadas. Instalado con
  `adb install -r`, sin borrar datos. SHA local e instalado coinciden;
  Android confirma apertura y actividad activa de Rolendario.
- Evidencia en `.build-outputs/plan063/verification.json` y logs del mismo
  directorio. Ajuste local sobre `7799535`, sin commit ni push nuevos.
