<p align="center">
  <img src="docs/images/rolendario-icon.svg" alt="Icono de Rolendario" width="112" height="112">
</p>

<h1 align="center">Rolendario</h1>

<p align="center">
  Calendario para consultar roles de trabajo por turnos, como 6x6, 8x8 o 2D-2N-4L,<br>
  configurable a tu ciclo. Disponible para Android y sin conexión.
</p>

<p align="center">
  <a href="#capturas">Capturas</a> ·
  <a href="#configurar-el-rol">Configurar el rol</a> ·
  <a href="docs/desarrollo.md">Guía técnica</a>
</p>

## Capturas

Dos de sus seis temas, con el mismo calendario y la misma fecha seleccionada.

<table>
  <tr>
    <th align="center">Tema claro · Perla y dorado</th>
    <th align="center">Tema oscuro · Carbón y oro</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/tema-claro.png" alt="Rolendario con el tema Perla y dorado: calendario de octubre de 2026 y detalle del día 14" width="320"></td>
    <td align="center"><img src="docs/images/tema-oscuro.png" alt="Rolendario con el tema Carbón y oro: el mismo calendario de octubre de 2026 y detalle del día 14" width="320"></td>
  </tr>
</table>

## Funciones

- Cálculo de días de trabajo y descanso a partir de un ciclo configurable.
- Feriados nacionales de Latinoamérica de habla hispana y España, del país del teléfono o el que elijas en **Más opciones → Feriados**.
- Tus días de pago en **Más opciones → Pagos**: las fechas del Gobierno de Costa Rica (solo con los feriados de Costa Rica) o una regla quincenal, mensual, cada dos semanas o semanal, adelantada al día hábil anterior si cae en fin de semana o feriado.
- Marcas para anotar lo extra de un día (guardias, horas extra, disponibilidad) con su horario, y la **Bitácora**, que suma cada mes los días y las horas.
- Notas y recordatorios para cada día.
- Seis temas y etiquetas personalizables para trabajo y descanso.
- Almacenamiento en el dispositivo, sin conexión ni cuenta.

## Configurar el rol

1. Abre **Más opciones → Rol**.
2. **Arma tu ciclo**: elige un atajo (8x8, 24x48, 2D-2N-4L…) o agrega tramos de trabajo, libre, día o noche, cada uno con sus días y su nombre.
3. **¿Qué te toca hoy?**: indica en qué tramo estás y en qué día de ese tramo.
4. **¿Desde cuándo aplica?**: si cambias de rol, marca **Aplicar solo a partir de esta fecha** y elige el día. Los días anteriores siguen con el rol de antes y el historial se conserva. Sin marcarla, se recalcula todo el calendario con el nuevo rol y se borran los cambios anteriores.
5. Revisa la **Vista previa** y toca **Guardar**. Desde el mismo menú puedes cambiar los **Temas**.

La pantalla también muestra el historial del rol y el próximo cambio programado, si lo hay.

Para agregar una nota, selecciona un día y toca el botón **+**. Activa **Recordar** si quieres recibir un recordatorio.

Los recordatorios dependen de las restricciones de batería de Android y no son alarmas exactas. Las fechas de pago del Gobierno de Costa Rica son las que publica la Tesorería Nacional y se añaden en una actualización cada año; mientras un año no las tenga, el calendario no marca esos pagos y **Más opciones → Pagos** lo avisa. Si no trabajas para el Gobierno, elige ahí otra opción. Con los feriados de otro país no aparecen. Los recordatorios no muestran el texto de la nota en la pantalla de bloqueo.

## Desarrollo

Rolendario está construido con **Kotlin, Jetpack Compose y Room** y es compatible con **Android 7.0 o posterior**.

Consulta la [guía técnica](docs/desarrollo.md) para compilar, instalar una compilación de desarrollo, ejecutar las verificaciones y conocer la estructura del proyecto.

## Licencia

El código de Rolendario se distribuye bajo la [licencia MIT](LICENSE). Los símbolos de Material tienen su [propia licencia](docs/material-symbols.md).
