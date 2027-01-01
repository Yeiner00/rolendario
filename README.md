<p align="center"><strong>Español</strong> · <a href="README.en.md">English</a></p>

<p align="center">
  <img src="docs/images/rolendario-icon.svg" alt="Icono de Rolendario" width="112" height="112">
</p>

<h1 align="center">Rolendario</h1>

<p align="center">
  <strong>Tu rol de turnos, siempre a la vista.</strong><br>
  Calendario para Android que muestra qué te toca cada día según tu rol:
  6x6, 8x8, 24x48, 2D-2N-4L o el ciclo que armes.
</p>

<p align="center">
  <a href="https://github.com/Yeiner00/rolendario/actions/workflows/android.yml"><img src="https://github.com/Yeiner00/rolendario/actions/workflows/android.yml/badge.svg?branch=main" alt="Estado de la compilación"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0 o posterior">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin y Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/licencia-MIT-blue" alt="Licencia MIT"></a>
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=io.github.yeiner00.rolendario"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/es_badge_web_generic.png" width="196" alt="Descargar en Google Play"></a>
</p>

<p align="center">
  <a href="https://yeiner00.github.io/rolendario/">Sitio web</a> ·
  <a href="#primeros-pasos">Primeros pasos</a> ·
  <a href="CHANGELOG.md">Historial de cambios</a> ·
  <a href="https://yeiner00.github.io/rolendario/privacidad.html">Privacidad</a> ·
  <a href="https://github.com/Yeiner00/rolendario/issues/new/choose">Informar de un problema</a>
</p>

Funciona sin conexión, sin cuenta y sin anuncios. Disponible en español e inglés.

<p align="center">
  <img src="play-store/promocionales/es-419/captura-1-mes-y-dia.png" width="32%" alt="Mes y detalle del día">
  <img src="play-store/promocionales/es-419/captura-3-rol.png" width="32%" alt="Configuración del rol">
  <img src="play-store/promocionales/es-419/captura-6-bitacora.png" width="32%" alt="Bitácora">
</p>

## Novedades de la [versión 2.2](https://github.com/Yeiner00/rolendario/releases/tag/v2.2)

Desliza la tarjeta del día para cambiar de fecha, ajusta el horario de cada turno y elige entre 31 íconos y 10 colores para tus marcas. La Bitácora muestra el mes y los próximos siete días.

## Funciones

### Tu rol, claro

- Cada día con el color de lo que te toca, en vista mensual o por semana.
- Atajos para los roles más comunes (8x8, 24x48, 2D-2N-4L, mañana-tarde-noche)
  o un ciclo propio por tramos de día, noche, mañana, tarde y libre, cada uno
  con su nombre, color y horario.
- Cambios de rol a partir de una fecha, sin perder el historial anterior.

### Cada cosa en su día

- **Apuntes y marcas con varios avisos** el mismo día o días antes.
  El horario de la marca es independiente de sus avisos. Edita la marca del catálogo
  para definir los avisos de futuros registros. Cada registro permite ajustarlos
  y tocar la fecha para moverlo. Las notas pueden repetirse cada año.
- **Marcas** para lo que pasa fuera del rol: guardias de día o de noche, horas
  extra, disponibilidad, capacitaciones o las que crees tú, con horario y un
  detalle corto. Cada una se ve en el calendario con su propia insignia.
- **Bitácora**: todos los apuntes y marcas ordenados por mes, con buscador y
  filtros por tipo.

### Feriados y pagos

- Feriados nacionales de 20 países, incluidos Costa Rica, España y Estados Unidos. Se toma el país del teléfono o el que elijas.
- Días de pago quincenales, mensuales, cada dos semanas o semanales. Si caen en
  fin de semana o feriado, puedes adelantarlos al día hábil anterior.
- En Costa Rica, las fechas de pago del Gobierno publicadas por la Tesorería
  Nacional.

### A tu gusto

- Seis temas, tres claros y tres oscuros. **Marino y oro**, el predeterminado,
  usa fondo negro.
- Etiquetas y colores personalizables para cada tramo del rol.
- Compatible con TalkBack.

## Si usabas el APK 1.1

La versión de Google Play se instala como una aplicación distinta. Los apuntes
y el rol de la 1.1 se quedan en la instalación anterior. Conserva esa app hasta
que hayas copiado y comprobado tus datos en la nueva. No borres sus datos ni la
desinstales antes. Si ya instalaste Rolendario desde Google Play, puedes
actualizarlo desde la tienda.

## Primeros pasos

1. Abre **Más opciones → Rol**.
2. **Arma tu ciclo**: elige un atajo o agrega tramos de trabajo y libres, cada
   uno con sus días.
3. **¿Qué te toca hoy?**: indica en qué tramo estás y en qué día de ese tramo.
4. **¿Desde cuándo aplica?**: si cambias de rol, marca **Aplicar solo a partir
   de esta fecha**. Los días anteriores conservan el rol de antes; sin marcarla,
   el calendario se recalcula completo con el nuevo rol.
5. Revisa la vista previa y toca **Guardar**.

Para anotar algo, selecciona un día y toca **+**. Desde **Más opciones** también
se configuran los **Feriados**, los **Pagos**, las **Marcas** y los **Temas**.

> [!NOTE]
> **Avisar** abre el reloj para hoy. Para mañana puedes elegir el mismo día
> o un día antes y luego la hora. Para fechas posteriores, **Personalizar**
> permite elegir cualquier fecha desde hoy hasta el evento. Cada tarjeta muestra el aviso
> programado y permite editarlo o quitarlo. En Android 13 y posteriores el
> calendario usa USE_EXACT_ALARM. En Android 12 el acceso depende del sistema.
> Si Android impide la programación exacta, el aviso puede retrasarse.
> La pantalla de bloqueo oculta el contenido del registro.

## Privacidad

Rolendario guarda los datos en el almacenamiento privado de la app. Android puede
incluirlos en copias de seguridad y transferirlos a un teléfono nuevo según tus ajustes.
Rolendario no pide permiso de
acceso a Internet. Usa permisos para notificar, reprogramar avisos al reiniciar
el teléfono y programar alarmas exactas para los eventos del calendario. Consulta la [política de privacidad](https://yeiner00.github.io/rolendario/privacidad.html).

## Desarrollo

Rolendario está construido con **Kotlin**, **Jetpack Compose** y **Room**, y
funciona en **Android 7.0 (API 24) o posterior**.

```powershell
.\gradlew.bat :app:assembleDebug
```

La [guía técnica](docs/desarrollo.md) explica cómo compilar, verificar el
proyecto, actualizar los feriados y las fechas de pago, y cómo está organizado
el código.

## Cómo contribuir

Para informar de una vulnerabilidad, usa el [canal privado de seguridad](SECURITY.md).

Puedes [informar de un error o proponer una mejora](https://github.com/Yeiner00/rolendario/issues/new/choose).
Usa datos ficticios y oculta cualquier información personal en las capturas.
Para colaborar con código o documentación, consulta la [guía de contribución](CONTRIBUTING.md).

## Aviso

Rolendario es una aplicación independiente y no representa a ninguna
institución ni entidad del Gobierno. Las fechas de pago provienen del calendario
oficial de la Tesorería Nacional de Costa Rica y los feriados, de la biblioteca
de código abierto [python-holidays](https://github.com/vacanza/holidays). Ambos
se actualizan con cada versión de la app. Ante cualquier duda, consulta la
fuente oficial.

## Licencia

El código se distribuye bajo la [licencia MIT](LICENSE). Los símbolos de
Material Design tienen su [propia licencia](docs/material-symbols.md).
