# Plan 061: ajuste fino de la cabecera

Fecha: 2026-10-21. Solicitud: aumentar un poco la separación entre mes y año
y hacer ligeramente más pequeña la etiqueta HOY.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/CalendarHeader.kt`: separación
  mes/año de 4 a 6 dp; HOY de 18 a 17 sp, con altura de línea de 23 sp.
- Ajustar la reserva de ancho a la nueva separación para conservar los textos
  completos en ventanas estrechas y con fuente ampliada.
- `plans/README.md` y este plan. Sin otros cambios de UI, recursos o dependencias.

## Verificación

- Compilar Kotlin y ejecutar las tres pruebas existentes de `HeaderStabilityTest`:
  septiembre completo en 320 dp/fuente 1,3, áreas táctiles y centrado de HOY,
  posición estable del año y visibilidad/retorno al mes actual.
- Revisar el diff y conservar el área táctil mínima de 48 dp.

## STOP conditions

- Cambios concurrentes que impidan delimitar el ajuste: conservarlos y detener
  esa edición.
- Recortes, solapamientos o regresiones: corregir antes de entregar.
- Necesidad de cambios de DB, dependencias o gestos: detener esa ampliación.

## Estado

DONE. Separación mes/año de 6 dp y HOY de 17 sp/23 sp; reserva de ancho ajustada.
Kotlin compilado y las tres pruebas existentes de `HeaderStabilityTest` correctas,
sin fallos ni omitidas. Septiembre completo con fuente ampliada, centrado y área
táctil mínima conservados. Evidencia en `.build-outputs/plan061/header-validation.log`.
