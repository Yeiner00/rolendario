<p align="center">
  <img src="docs/images/rolendario-icon.svg" alt="Icono de Rolendario" width="112" height="112">
</p>

<h1 align="center">Rolendario</h1>

<p align="center">
  Calendario para consultar roles de trabajo, pensado principalmente para<br>
  roles policiales como 6x6, 8x8 pero configurable. Disponible para Android y sin conexión.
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
- Tus días de pago en **Más opciones → Pagos**: quincenal, mensual, cada dos semanas o semanal, adelantados al día hábil anterior si caen en fin de semana o feriado.
- Fechas de pago del Gobierno de Costa Rica, que se pueden ocultar (solo con los feriados de Costa Rica).
- Notas y recordatorios para cada día.
- Seis temas y etiquetas personalizables para trabajo y descanso.
- Almacenamiento en el dispositivo, sin conexión ni cuenta.

## Configurar el rol

1. Abre **Más opciones → Rol**.
2. Indica cuántos días trabajas, cuántos descansas y la fecha en que empieza un bloque de trabajo.
3. Guarda y consulta tu calendario. Desde el mismo menú puedes cambiar las **Etiquetas** y los **Temas**.

Si cambias de rol, configura el nuevo ciclo y su primer día de trabajo y marca **Aplicar solo a partir de esta fecha** antes de guardar. Ese día comienza un bloque completo del nuevo rol y sustituye los cambios que hubiera desde esa fecha en adelante. Si cae dentro de un bloque de trabajo del rol anterior, los días previos de ese mismo bloque pasan a ser libres; el historial más antiguo se conserva. Sin marcar la casilla, se recalcula todo el calendario con el rol indicado y se eliminan los cambios de rol anteriores. El formulario también muestra el próximo cambio programado, si lo hay.

Para agregar una nota, selecciona un día y toca el botón **+**. Activa **Avisarme** si quieres recibir un recordatorio.

Los recordatorios dependen de las restricciones de batería de Android y no son alarmas exactas. Las fechas de pago del Gobierno de Costa Rica son las que publica la Tesorería Nacional y se añaden en una actualización cada año; mientras un año no las tenga, el calendario no marca esos pagos y **Más opciones → Pagos** lo avisa. Si no trabajas para el Gobierno, desactívalas ahí. Con los feriados de otro país no aparecen. Los recordatorios no muestran el texto de la nota en la pantalla de bloqueo.

## Desarrollo

Rolendario está construido con **Kotlin, Jetpack Compose y Room** y es compatible con **Android 7.0 o posterior**.

Consulta la [guía técnica](docs/desarrollo.md) para compilar, instalar una compilación de desarrollo, ejecutar las verificaciones y conocer la estructura del proyecto.

## Licencia

El código de Rolendario se distribuye bajo la [licencia MIT](LICENSE). Los símbolos de Material tienen su [propia licencia](docs/material-symbols.md).
