# Material Symbols locales

Los doce `app/src/main/res/drawable/symbol_*.xml` proceden de [Google Material Symbols](https://github.com/google/material-design-icons/tree/49d4db35df873165d6bd6ba09b063c7dafbac2f4/symbols/android).

- Commit de origen: `49d4db35df873165d6bd6ba09b063c7dafbac2f4`.
- Familia: `materialsymbolsrounded`; fill=1, weight=400, grade=0, optical size=24.
- Patrón de origen: `symbols/android/{nombre}/materialsymbolsrounded/{nombre}_fill1_24px.xml`.
- Nombres: `arrow_back`, `arrow_forward`, `arrow_drop_down`, `calendar_month`, `edit`, `keyboard_arrow_left`, `keyboard_arrow_right`, `more_vert`, `payments`, `settings`, `star`, `today`.
- `calendar_month` sustituye el antiguo `DateRange`; los consumidores conservan su tamaño y descripción.
- Cambios locales: prefijo `symbol_` del nombre de archivo, comentario de procedencia, retirada de `?attr/colorControlNormal` (el tint lo proporciona Compose) y `android:autoMirrored=true` en las cuatro flechas direccionales (conservado si ya existía).
- Copyright: Google / autores de Material Design Icons. Licencia Apache-2.0 original empaquetada en `app/src/main/assets/licenses/material-symbols.txt`.

No hay descarga en ejecución ni fuente remota. Los recursos se cargan mediante `painterResource` y se tiñen en `Icon`, como el resto de la interfaz. La [guía oficial](https://developer.android.com/develop/ui/compose/graphics/images/material) recomienda estos vectores frente a la biblioteca Material Icons retirada.
