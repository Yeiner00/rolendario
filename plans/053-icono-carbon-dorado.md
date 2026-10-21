# Plan 053: icono carbón y dorado

Fecha: 2026-10-20. Estado: DONE.
Autorización: usar la imagen elegida como icono e instalar la app en el teléfono.

## Alcance autorizado

- Adaptar el calendario de seis casillas marfil/doradas sobre carbón de la
  imagen adjunta a los VectorDrawable del launcher, sin el margen blanco de
  presentación. Mantener la silueta legible y el fondo separado para las
  máscaras adaptativas y el icono monocromo existentes.
- Editar únicamente `app/src/main/res/drawable/ic_launcher_{background,foreground}.xml`
  y regenerar los diez WebP de `app/src/main/res/mipmap-*/ic_launcher*.webp`
  con el script existente. Actualizar README, índice y este plan.
- Validar recursos, ejecutar la validación canónica con performance e instalar
  `app-performance.apk` mediante `adb install -r`, conservando los datos.
- Comprobar apertura e identidad del APK instalado. Sin commit ni push.

## STOP conditions

- Cambios ajenos que no se puedan delimitar: detener esa edición y reportar.
- Necesidad de alterar código de negocio, DB, dependencias o Gradle: detener
  esa ampliación y reportar.
- Error de recursos o build: resolver antes de instalar.
- Dispositivo no disponible o instalación rechazada: conservar evidencia;
  no desinstalar, borrar datos ni cambiar ajustes de seguridad del teléfono.

## Verificación

- Diseño adaptado a vectores nativos: fondo carbón, anillas doradas y seis
  casillas marfil/doradas alternadas. Sin borde blanco de la imagen de muestra.
  Se conservan las referencias adaptativas y monocromas existentes.
- Diez WebP regenerados y decodificados correctamente, de 48 a 192 px;
  revisión visual local de la variante cuadrada y circular.
- Validación canónica offline: **167/167** pruebas correctas, sin fallos ni
  omisiones; compile/assemble debug, lint y performance/runner correctos.
  Lint: **0 errores, 6 avisos**. Sin modificaciones de lógica o toolchain.
- Evidencia copiada a `.build-outputs/plan053/final/`; ejecución original
  en `.build-outputs/plan046/final/`.
- `adb install -r`: **Success** en Redmi `25062RN2DL`, serie `f0f8c874`.
  Apertura con `Status: ok` y proceso activo. `firstInstallTime` permanece
  `2026-05-24 16:51:25`; actualización `2026-10-20 22:54:54`.
- SHA-256 del APK local e instalado idéntico:
  `5cb72a58ff8c442c67f8ebe20baa126f55256d957d86f6232a11f226c53c984c`.
- Sin capturas del teléfono ni mediciones de FPS. La comprobación visual del
  launcher queda disponible en el dispositivo. Cambios ajenos preservados;
  sin commit ni push.
