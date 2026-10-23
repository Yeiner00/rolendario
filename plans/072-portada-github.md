# Plan 072: portada visual de GitHub

Fecha: 2026-10-22. Autorización: propuesta de portada con icono, descripción y dos capturas reales; «teléfono conectado, adelante».

## Alcance

- Rediseñar `README.md` como presentación de la app.
- Conservar el contenido técnico anterior en `docs/desarrollo.md`, corrigiendo sus enlaces relativos.
- Añadir en `docs/images/` el icono derivado de los vectores vigentes y dos capturas reales del teléfono, una por tema.
- Registrar el resultado en este plan y su índice.
- Usar la instalación existente; sin cambios de código, dependencias ni datos personales. Sin commit ni push.

## Pasos

1. Capturar Perla y dorado y Carbón y oro con el mismo mes, selección y posición del panel.
2. Presentar icono, descripción breve, imágenes y funciones principales; enlazar la guía técnica.
3. Verificar imágenes, enlaces locales y diferencias, y revisar una previsualización de la portada.

## STOP conditions

- Si los cambios concurrentes impiden delimitar una edición documental, detener esa edición y conservar el trabajo ajeno.
- Si el dispositivo bloquea la interacción, solicitar la selección manual del tema; no modificar ajustes globales ni permisos del teléfono.
- Si una captura expone notas personales o contenido de otra aplicación, excluirla de los recursos versionables.
- Si hace falta instalar o modificar la app para conseguir una captura, detener esa vía y mantener el alcance documental.

## Estado

DONE en el alcance local. Sin commit ni push.

- Portada centrada con icono, descripción, capturas comparables, funciones y primeros pasos.
- Icono SVG derivado de las capas vectoriales vigentes, con máscara redondeada para documentación; no modifica los recursos de la app.
- Dos PNG originales de 1080 × 2340 del teléfono, sin reconstrucción ni cambios de contenido. Mismo calendario de octubre de 2026, día 14 seleccionado y panel en la misma posición. La tarjeta visible es el aviso fijo de primera quincena; no hay notas personales visibles.
- El usuario seleccionó los temas manualmente porque Android bloquea `adb shell input`; no se cambiaron permisos ni ajustes globales.
- Contenido técnico anterior conservado íntegro en `docs/desarrollo.md`, con título, enlace de regreso y enlaces relativos adaptados.
- Comprobados 11 enlaces, imágenes locales y anclas; SVG válido; dimensiones, firma PNG y coincidencia SHA-256 con las capturas originales.
- `git diff --check` correcto para los archivos documentales editados.
- Portada renderizada y revisada visualmente en el navegador local. Captura completa de revisión en `.build-outputs/readme-portada-20261022/portada-preview.png` (ignorada). La vista previa aproxima la presentación de GitHub; no equivale a una publicación remota.
- Sin builds ni pruebas de la app: esta entrega solo cambia documentación y recursos de portada. Los cambios concurrentes de los planes 070/071 se conservan.

## Entrega acumulada autorizada

El 2026-10-22 el usuario solicita commit y push de todos los cambios pendientes.
Se conservan las dos capturas originales y el icono, verificados nuevamente por
SHA-256; SVG válido y enlaces locales de portada/guía técnica comprobados.
La guía técnica refleja el contorno actual de 0,35 dp, Acerca de y el uso de
BuildConfig para VERSION_NAME. El conjunto de la app se valida por separado
en `.build-outputs/pre-push-20261022/`: 195/195, debug/lint y optimizados correctos.
La revisión física de los cambios de la app sigue pendiente del usuario.
