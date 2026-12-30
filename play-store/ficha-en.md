# Rolendario on Google Play · English (United States) · en-US

## App name (27/30)

```
Rolendario - Shift Calendar
```

## Short description (64/80)

```
Shift calendar with custom rotations, marks, notes and reminders
```

## Full description (2428/4000)

```
Rolendario is a shift calendar for checking workdays and days off, logging additional activities and setting reminders.

Work rotations
• A rotation defines how shifts and days off repeat. Choose a preset such as 24 hours on and 48 hours off, or build your own cycle.
• Set the length, name, color and hours for each block. A cycle might include two day shifts, two night shifts and four days off.
• Select your current day in the cycle. Rolendario calculates your shifts and displays them by week or month.
• When you change rotations, choose a start date to keep your previous schedule intact.

Marks
• Marks identify activities on specific dates without changing your rotation.
• Log extra shifts, overtime, on-call duty and training, or create your own marks with a name and badge.
• Each entry can include hours and a short description. For example, you can log an extra shift from 6 PM to 10 PM on a day off.

Notes and reminders
• Add notes to a date and choose whether they repeat each year.
• Set one or more reminders for each note or mark, on the same day or in advance.
• Move an entry to another date and adjust its reminders.

Logbook
• Browse notes and marks by month, search by text or filter by entry type. For example, you can see which days you logged overtime.

Holidays and paydays
• View holidays for 20 countries, including U.S. federal holidays and national holidays in Costa Rica, Mexico and Spain.
• Set weekly, biweekly, semimonthly or monthly paydays. If a payday falls on a weekend or holiday, you can display it on the previous business day.
• Select Costa Rican holidays to see the option for government pay dates in 2026 and 2027.

Language and privacy
Rolendario is available in English and Spanish with three light and three dark themes. It works offline, with no account or ads. The app stores data on your phone. Depending on your settings, Android may back it up or transfer it to another device.

Sources and independence
Rolendario is an independent app and does not represent any government or public agency. Holiday dates come from the open-source python-holidays library. Costa Rican government pay dates come from the calendars published by Costa Rica’s National Treasury.

2026 · https://www.hacienda.go.cr/docs/CalendarioDeSalariosYPensiones2026.pdf
2027 · https://www.hacienda.go.cr/docs/Calendario_Salarios_y_Pensiones_2027.pdf

Source code · https://github.com/Yeiner00/rolendario
```

## Release notes for 2.2 (314/500)

```
• Swipe the day card sideways to change dates or up to see the details. Text adjusts to the available space.
• Customize your marks with 19 new icons, including a birthday cake, and two new colors.
• Set the hours for each shift in your rotation.
• Browse the logbook by month and keep the next seven days in view.
```

## Recursos para Play Console

Usa el mismo icono y el mismo banner para ambos idiomas. Sube las [seis capturas de teléfono](promocionales/en-US/) en orden numérico. Cada PNG mide 1080 × 1920 píxeles. La [vista de conjunto](promocionales/vista-en-US.png) sirve solo para revisar el orden.

| Recurso | Texto alternativo |
|---|---|
| [Icono de 512 × 512](icono-512.png) | Cream and gold calendar on a dark background. |
| [Banner de 1024 × 500](banner-turnos-1024x500.png) | Rolendario between a nurse, an industrial worker, a security officer and a firefighter. Two suns and two moons show day and night shifts. |
| [Captura 1](promocionales/en-US/screenshot-1-month-and-day.png) | Full month and selected day with shift hours, overtime, first aid training and a shift swap reminder. |
| [Captura 2](promocionales/en-US/screenshot-2-month.png) | Monthly calendar with color-coded day shifts, night shifts and days off, plus holidays and paydays. |
| [Captura 3](promocionales/en-US/screenshot-3-rotation.png) | Rotation setup for two day shifts, two night shifts and four days off, with hours and colors for each block. |
| [Captura 4](promocionales/en-US/screenshot-4-marks.png) | Menu to add a note, day or night duty, overtime, on-call duty or training. |
| [Captura 5](promocionales/en-US/screenshot-5-week.png) | Weekly view with overtime, first aid training and a reminder to swap shifts. |
| [Captura 6](promocionales/en-US/screenshot-6-logbook.png) | Logbook with a search box, filters by type and upcoming notes and marks. |

## Cómo subirla en Play Console

1. **Generar la versión 2.2.** `versionCode` ya está en 5. Correr
   `scripts/Build-Release.ps1` y guardar el AAB que genera.
2. **Agregar el inglés a la ficha.** Play Console → Rolendario → *Crecimiento
   de usuarios* → *Presencia en la tienda* → *Ficha principal de Play Store* →
   *Administrar traducciones* → *Agregar tus propias traducciones* →
   **Inglés (Estados Unidos) – en-US**. El español sigue como idioma
   predeterminado.
3. **Llenar la traducción en-US.** En el selector de idioma de la ficha, elegir
   en-US y pegar el nombre, la descripción breve y la completa de este archivo.
   Subir `banner-turnos-1024x500.png` y las seis capturas de `promocionales/en-US/`.
   El icono es el mismo para todos los idiomas.
4. **Abrir Estados Unidos.** *Producción* → *Países o regiones* → *Agregar
   países o regiones* → marcar **Estados Unidos**. Si la app está en prueba
   cerrada o interna, hacer lo mismo en esa pista.
5. **Publicar la versión.** En la pista que uses, *Crear nueva versión*, subir
   el AAB 2.2 y escribir las notas en los dos idiomas: en-US las de este
   archivo, es-419 las de `ficha.md`.
6. **Revisar y enviar.** *Resumen de publicación* → enviar a revisión. La
   política de privacidad es una sola URL para toda la app: la de español ya
   enlaza a la versión en inglés (`privacy.html`).
