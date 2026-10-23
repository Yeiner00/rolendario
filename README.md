<p align="center">
  <img src="docs/images/rolendario-icon.svg" alt="Icono de Rolendario" width="112" height="112">
</p>

<h1 align="center">Rolendario</h1>

<p align="center">
  <strong>Tus turnos, tus días libres y tus notas en un solo calendario.</strong>
</p>

<p align="center">
  Calendario de turnos rotativos para Android, con feriados de Costa Rica,<br>
  notas y recordatorios. Funciona sin conexión.
</p>

<p align="center">
  <a href="#así-se-ve">Ver la app</a> ·
  <a href="#empieza-con-tu-rol">Configurar tu rol</a> ·
  <a href="docs/desarrollo.md">Guía técnica</a>
</p>

## Así se ve

Dos de sus ocho temas, con el mismo calendario y la misma fecha seleccionada.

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

Capturas reales de la app en Android.

## Tu calendario, a tu manera

- **Turnos que siguen tu ciclo.** Configura los días de trabajo, los días libres y una fecha de inicio; consulta cómo se distribuyen en el calendario.
- **Feriados de Costa Rica.** Identifica los feriados y consulta su detalle al seleccionar la fecha.
- **Notas y recordatorios.** Guarda varias notas por día y elige si quieres recibir un aviso.
- **Ocho temas.** Carbón y oro es el predeterminado; Negro OLED integra calendario y detalle sobre negro puro, con los turnos diferenciados por el color del número. También puedes elegir otras paletas claras y oscuras y personalizar las etiquetas de trabajo y descanso.
- **Mes y detalle juntos.** Desliza el panel para consultar tus notas; al ampliarlo, el calendario se recoge a la semana seleccionada.
- **Disponible sin conexión.** El calendario y las notas se guardan en el dispositivo; puedes usar la app sin crear una cuenta.

## Empieza con tu rol

1. Abre **Más opciones → Rol**.
2. Indica cuántos días trabajas, cuántos descansas y la fecha en que empieza un bloque de trabajo.
3. Guarda y consulta tu calendario. Desde el mismo menú puedes cambiar las **Etiquetas** y los **Temas**.

Si cambias de rol, configura el nuevo ciclo y su primer día de trabajo y marca **Aplicar solo a partir de esta fecha** antes de guardar. Ese día comienza un bloque completo del nuevo rol y sustituye los cambios que hubiera desde esa fecha en adelante. Si cae dentro de un bloque de trabajo del rol anterior, los días previos de ese mismo bloque pasan a ser libres; el historial más antiguo se conserva. Sin marcar la casilla, se recalcula todo el calendario con el rol indicado y se eliminan los cambios de rol anteriores. El formulario también muestra el próximo cambio programado, si lo hay.

Para agregar una nota, selecciona un día y toca el botón **+**. Activa **Avisarme** si quieres recibir un recordatorio.

Los recordatorios dependen de las restricciones de batería de Android y no son alarmas exactas. Los marcadores de pago que aparecen en las capturas corresponden únicamente a fechas definidas para 2026.

## Desarrollo

Rolendario está construido con **Kotlin, Jetpack Compose y Room** y es compatible con **Android 7.0 o posterior**.

Consulta la [guía técnica](docs/desarrollo.md) para compilar, instalar una compilación de desarrollo, ejecutar las verificaciones y conocer la estructura del proyecto.
