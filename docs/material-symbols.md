# Material Symbols locales

Los `app/src/main/res/drawable/symbol_*.xml` proceden de [Google Material Symbols](https://github.com/google/material-design-icons/tree/49d4db35df873165d6bd6ba09b063c7dafbac2f4/symbols/android).

- Commit de origen: `49d4db35df873165d6bd6ba09b063c7dafbac2f4`.
- Familia: `materialsymbolsrounded`; fill=1, weight=400, grade=0, optical size=24.
- Patrón de origen: `symbols/android/{nombre}/materialsymbolsrounded/{nombre}_fill1_24px.xml`.
- Nombres: `arrow_drop_down`, `calendar_month`, `edit`, `keyboard_arrow_left`, `keyboard_arrow_right`, `label`, `more_vert`, `palette`, `payments`, `star`.
- `calendar_month` sustituye el antiguo `DateRange`; los consumidores conservan su tamaño y descripción.
- `label` representa Etiquetas y `palette` representa Temas en el menú de opciones.
- Cambios locales: prefijo `symbol_` del nombre de archivo, comentario de procedencia, retirada de `?attr/colorControlNormal` (el tint lo proporciona Compose) y `android:autoMirrored=true` en las dos flechas direccionales (conservado si ya existía, también en `label`).
- Copyright: Google / autores de Material Design Icons. Licencia Apache-2.0 original empaquetada en `app/src/main/assets/licenses/material-symbols.txt`.

No hay descarga en ejecución ni fuente remota. Los recursos se cargan mediante `painterResource` y se tiñen en `Icon`, como el resto de la interfaz. La [guía oficial](https://developer.android.com/develop/ui/compose/graphics/images/material) recomienda estos vectores frente a la biblioteca Material Icons retirada.

## Material Icons Round

`symbol_manage_search.xml`, `symbol_notifications.xml`, `symbol_search.xml` y `symbol_sticky_note.xml` proceden de la variante Round de
[Material Icons](https://github.com/google/material-design-icons) incluida como
clip art en Android Studio (`round_manage_search_24`, `round_notifications_24`, `round_search_24`, `round_sticky_note_2_24`). Mismos
cambios locales: nombre de archivo, comentario de procedencia y retirada del tint.
Licencia Apache-2.0, la misma que ya se empaqueta en `assets/licenses/material-symbols.txt`.
