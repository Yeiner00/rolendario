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
  <strong><a href="https://play.google.com/store/apps/details?id=io.github.yeiner00.rolendario">Descargar en Google Play</a></strong> ·
  <a href="https://yeiner00.github.io/rolendario/">Calendario de turnos</a> ·
  <a href="https://yeiner00.github.io/rolendario/en/">Shift calendar in English</a>
</p>

<p align="center">
  <a href="#capturas">Capturas</a> ·
  <a href="#funciones">Funciones</a> ·
  <a href="#primeros-pasos">Primeros pasos</a> ·
  <a href="#privacidad">Privacidad</a> ·
  <a href="docs/desarrollo.md">Guía técnica</a>
</p>

---

Rolendario está pensado para quienes trabajan por roles rotativos: seguridad,
salud, industria, cuerpos de emergencia o cualquier trabajo con turnos que se
repiten. Eliges tu rol, le dices qué te toca hoy y la app calcula todo el
calendario, con feriados, días de pago y lo que anotes en cada día. Funciona
sin Internet, sin cuenta y sin anuncios.

## Capturas

<table>
  <tr>
    <td align="center" width="20%"><img src="play-store/captura-1-mes-marino-y-oro.png" alt="Calendario de diciembre de 2026 con el tema Marino y oro: días de trabajo, noches y libres en colores, feriados, pagos e insignias de marcas" width="160"></td>
    <td align="center" width="20%"><img src="play-store/captura-2-agregar-crema-y-dorado.png" alt="Tema Crema y dorado: menú para agregar un apunte o una marca, como guardias, horas extra, disponibilidad o capacitación, sobre el detalle del día" width="160"></td>
    <td align="center" width="20%"><img src="play-store/captura-3-semana-carbon-y-oro.png" alt="Vista por semana con el tema Carbón y oro y el panel del día con horas extra, una capacitación y un aviso" width="160"></td>
    <td align="center" width="20%"><img src="play-store/captura-4-bitacora-perla-y-dorado.png" alt="Bitácora con el tema Perla y dorado: buscador, filtros por tipo y los próximos apuntes y marcas del mes" width="160"></td>
    <td align="center" width="20%"><img src="play-store/captura-5-rol-blanco-naval.png" alt="Pantalla Configurar rol con el tema Blanco naval: atajos de roles y tramos de día, noche y libre" width="160"></td>
  </tr>
  <tr>
    <td align="center"><sub><b>Tu mes</b><br>Marino y oro</sub></td>
    <td align="center"><sub><b>Apuntes y marcas</b><br>Crema y dorado</sub></td>
    <td align="center"><sub><b>Vista por semana</b><br>Carbón y oro</sub></td>
    <td align="center"><sub><b>Bitácora</b><br>Perla y dorado</sub></td>
    <td align="center"><sub><b>Tu rol</b><br>Blanco naval</sub></td>
  </tr>
</table>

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

- Feriados nacionales de 19 países: España y toda Latinoamérica de habla
  hispana. Se toma el país del teléfono o el que elijas.
- Días de pago quincenales, mensuales, cada dos semanas o semanales. Si caen en
  fin de semana o feriado, se adelantan al día hábil anterior.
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
desinstales antes. La versión 2.0 de Play se actualiza con el mismo identificador.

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
el teléfono y programar alarmas exactas para los eventos del calendario. Consulta la [política de privacidad](docs/privacidad.html).

## Desarrollo

Rolendario está construido con **Kotlin**, **Jetpack Compose** y **Room**, y
funciona en **Android 7.0 (API 24) o posterior**.

```powershell
.\gradlew.bat :app:assembleDebug
```

La [guía técnica](docs/desarrollo.md) explica cómo compilar, verificar el
proyecto, actualizar los feriados y las fechas de pago, y cómo está organizado
el código.

## Aviso

Rolendario es una aplicación independiente y no representa a ninguna
institución ni entidad del Gobierno. Las fechas de pago provienen del calendario
oficial de la Tesorería Nacional de Costa Rica y los feriados, de la biblioteca
de código abierto [python-holidays](https://github.com/vacanza/holidays); ambos
se actualizan con cada versión de la app. Ante cualquier duda, consulta la
fuente oficial.

## Licencia

El código se distribuye bajo la [licencia MIT](LICENSE). Los símbolos de
Material Design tienen su [propia licencia](docs/material-symbols.md).
