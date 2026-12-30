# Material Symbols locales

Los `app/src/main/res/drawable/symbol_*.xml` proceden de [Google Material Symbols](https://github.com/google/material-design-icons/tree/49d4db35df873165d6bd6ba09b063c7dafbac2f4/symbols/android).

- Commit de origen: `49d4db35df873165d6bd6ba09b063c7dafbac2f4`.
- Familia: `materialsymbolsrounded`; fill=1, weight=400, grade=0, optical size=24.
- Patrón de origen: `symbols/android/{nombre}/materialsymbolsrounded/{nombre}_fill1_24px.xml`.
- Nombres: `arrow_drop_down`, `calendar_month`, `edit`, `keyboard_arrow_left`, `keyboard_arrow_right`, `label`, `more_vert`, `palette`, `payments`.
- `calendar_month` sustituye el antiguo `DateRange`; los consumidores conservan su tamaño y descripción.
- `label` representa Etiquetas y `palette` representa Temas en el menú de opciones.
- Cambios locales: prefijo `symbol_` del nombre de archivo, comentario de procedencia, retirada de `?attr/colorControlNormal` (el tint lo proporciona Compose) y `android:autoMirrored=true` en las dos flechas direccionales (conservado si ya existía, también en `label`).
- Copyright: Google / autores de Material Design Icons. Licencia Apache-2.0 original empaquetada en `app/src/main/assets/licenses/material-symbols.txt`.

No hay descarga en ejecución ni fuente remota. Los recursos se cargan mediante `painterResource` y se tiñen en `Icon`, como el resto de la interfaz. La [guía oficial](https://developer.android.com/develop/ui/compose/graphics/images/material) recomienda estos vectores frente a la biblioteca Material Icons retirada.

## Material Icons Round

`symbol_label.xml`, `symbol_manage_search.xml`, `symbol_notifications.xml`, `symbol_search.xml` y `symbol_sticky_note.xml` proceden de la variante Round de
[Material Icons](https://github.com/google/material-design-icons) incluida como
clip art en Android Studio (`round_label_24`, `round_manage_search_24`, `round_notifications_24`, `round_search_24`, `round_sticky_note_2_24`).
Acerca de usa del mismo origen `symbol_info.xml`, `symbol_mail.xml`, `symbol_privacy_tip.xml`,
`symbol_code.xml`, `symbol_description.xml` y `symbol_auto_stories.xml` (`round_info_24`,
`round_mail_24`, `round_privacy_tip_24`, `round_code_24`, `round_description_24`,
`round_auto_stories_24`). Más opciones → Feriados usa `symbol_flag.xml` (`round_flag_24`). Mismos
cambios locales: nombre de archivo, comentario de procedencia y retirada del tint.
Licencia Apache-2.0, la misma que ya se empaqueta en `assets/licenses/material-symbols.txt`.

### Íconos de marca

Los íconos que se eligen para una marca (Más opciones → Marcas) viven como trazos en
`ui/screens/MarkIcons.kt`, no como drawables: la celda los dibuja con `Path` sin crear un
`Painter` por día. Son los `pathData` de la misma variante Round de Material Icons
(`round_schedule_24`, `round_phone_24`, `round_school_24`, `round_local_hospital_24`,
`round_local_fire_department_24`, `round_shield_24`, `round_directions_car_24`,
`round_groups_24`, `round_attach_money_24`, `round_star_24`,
`round_cake_24`, `round_favorite_24`, `round_card_giftcard_24`,
`round_home_24`, `round_pets_24`, `round_child_friendly_24`,
`round_work_24`, `round_build_24`, `round_shopping_cart_24`,
`round_restaurant_24`, `round_local_cafe_24`, `round_medication_24`,
`round_fitness_center_24`, `round_sports_soccer_24`, `round_music_note_24`,
`round_local_movies_24`, `round_directions_bus_24`, `round_flight_24`,
`round_beach_access_24`), sin cambios. El sol y la
luna son trazos propios. Misma licencia Apache-2.0.
