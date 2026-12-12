# Play Store listing · English (United States)

Textos e imágenes para la traducción en-US de la ficha. Abajo, los pasos para
subirla en Play Console.

## App name (max. 30)

```
Rolendario: Shift Calendar
```

## Short description (max. 80)

```
Track 24/48, 4-on-4-off or custom shifts offline. No account needed.
```

## Full description (max. 4000)

```
See your day shifts, night shifts and days off at a glance. Pick a rotation or build your own, then choose where you are in the cycle today. Rolendario fills in your calendar.

Made for people who work rotating shifts: firefighters, nurses, police, plant and security workers. 24/48, 4 on 4 off, 2 days 2 nights 4 off, mornings-afternoons-nights or any other cycle.

YOUR SHIFT CALENDAR
• See your shifts by color in a monthly or weekly view.
• Shortcuts for common rotations, or build your cycle block by block: days, nights, mornings, afternoons and days off, each with its own name, color and hours.
• Change rotations from a date without losing your history.

EVERYTHING ON ITS DAY
• Add notes to any day and set one-time or yearly reminders. You choose the time, though Android may delay delivery.
• Marks for what happens outside your rotation: on-call shifts, overtime, training or your own, with their hours and a short detail, like the course name.
• Each mark shows on the calendar with its own color badge.
• The Logbook brings all your notes and marks together by month, with search and filters by type.

HOLIDAYS AND PAYDAYS
• Federal holidays in the United States, plus national holidays for Spain and Spanish-speaking Latin America.
• Your paydays: semimonthly, monthly, biweekly or weekly. You can move weekend and holiday paydays to the previous business day.
• Government pay dates for Costa Rica.

YOUR WAY
• Six themes, three light and three dark. Navy and gold, the default, has a black background.
• In English or Spanish, following your phone's language.

YOUR DATA IS YOURS
Rolendario works offline, with no account or ads. It stores your data on your phone and has no internet permission. Depending on your settings, Android may back up your data or transfer it to another device.

NOTICE
Rolendario is an independent app and does not represent any employer, agency or government. Holiday dates come from the open-source python-holidays library. Costa Rican government pay dates come from the salary and pension calendars published by Costa Rica’s National Treasury.
2026 · https://www.hacienda.go.cr/docs/CalendarioDeSalariosYPensiones2026.pdf
2027 · https://www.hacienda.go.cr/docs/Calendario_Salarios_y_Pensiones_2027.pdf

Rolendario is open source: https://github.com/Yeiner00/rolendario
```

## Release notes 2.1 (max. 500)

```
Rolendario now speaks English.

• Every screen, reminder and message in English when your phone is in English.
• Dates in US format.
• Shift times and reminders follow your phone’s 12- or 24-hour clock.
• U.S. federal holidays.
```

## Graphics

| Recurso | Archivo | Requisito de Play |
|---|---|---|
| Icono | `icono-512.png` (el mismo de español) | 512×512 PNG RGBA de 32 bits |
| Gráfico destacado | `en/feature-graphic.png` | 1024×500 PNG sin transparencia |
| Capturas del teléfono | `en/screenshot-1` a `en/screenshot-5` (en ese orden) | 2 a 8, proporción máxima 2:1 |

Las capturas se tomaron con la app en inglés, datos de ejemplo de EE. UU.
(feriados federales, pago cada dos semanas) y los mismos temas que las de
español.

## Cómo subirla en Play Console

1. **Generar la versión 2.1.** `versionCode` ya está en 4. Correr
   `scripts/Build-Release.ps1` y guardar el AAB que genera.
2. **Agregar el inglés a la ficha.** Play Console → Rolendario → *Crecimiento
   de usuarios* → *Presencia en la tienda* → *Ficha principal de Play Store* →
   *Administrar traducciones* → *Agregar tus propias traducciones* →
   **Inglés (Estados Unidos) – en-US**. El español sigue como idioma
   predeterminado.
3. **Llenar la traducción en-US.** En el selector de idioma de la ficha, elegir
   en-US y pegar el nombre, la descripción breve y la completa de este archivo.
   Subir el gráfico destacado y las cinco capturas de `en/`. El icono es el
   mismo para todos los idiomas.
4. **Abrir Estados Unidos.** *Producción* → *Países o regiones* → *Agregar
   países o regiones* → marcar **Estados Unidos**. Si la app está en prueba
   cerrada o interna, hacer lo mismo en esa pista.
5. **Publicar la versión.** En la pista que uses, *Crear nueva versión*, subir
   el AAB 2.1 y escribir las notas en los dos idiomas: en-US las de este
   archivo, es-419 las de `ficha.md`.
6. **Revisar y enviar.** *Resumen de publicación* → enviar a revisión. La
   política de privacidad es una sola URL para toda la app: la de español ya
   enlaza a la versión en inglés (`privacy.html`).
