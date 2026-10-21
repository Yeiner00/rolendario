# Plan 054: iconos y continuidad del menú de opciones

Fecha: 2026-10-21. Solicitud: quitar el separador entre Etiquetas y Temas y
usar iconos ilustrativos para ambas opciones, conservando el calendario de Rol.

## Alcance autorizado

- `app/src/main/java/com/example/ui/screens/MainScreen.kt`: quitar el separador
  y usar un símbolo de etiqueta para Etiquetas.
- `app/src/main/java/com/example/ui/screens/ThemeMenuItems.kt`: usar una paleta
  para Temas.
- `app/src/main/res/drawable/symbol_label.xml` y `symbol_palette.xml`: vectores
  oficiales Material Symbols Rounded del mismo commit y estilo del inventario.
- `docs/material-symbols.md`, `plans/README.md` y este plan.
- Sin cambios de comportamiento, textos, tags, DB, dependencias ni gestos.

## Pasos y verificación

1. Incorporar los dos vectores con procedencia y licencia existentes.
2. Sustituir los lápices del menú y retirar su separador.
3. Ejecutar `scripts/Validate-Project.ps1 -Offline -IncludePerformance`, revisar
   diff y registrar resultados. Reutilizar pruebas existentes; sin capturas.

## STOP conditions

- Ediciones concurrentes imposibles de delimitar: conservar y detener esa edición.
- Vectores sin procedencia/licencia verificable: detener su incorporación.
- Necesidad de cambiar DB, dependencias o comportamiento: detener la ampliación.
- Fallo de entorno: conservar evidencia e informar el límite.

## Estado

DONE. Solicitud posterior: «solo commit una vez listo, aun no instalar
para aplicar unos cambios mas». Entrega mediante commit local; sin instalación ni push.

## Resultado

- Menú continuo Rol / Etiquetas / Temas, sin separador. Etiquetas usa `label`
  y Temas usa `palette`, ambos Rounded fill=1 de 24 dp. El calendario de Rol,
  los textos, tags y acciones se conservan.
- Vectores descargados del commit oficial del inventario, con Apache-2.0 ya
  empaquetada. XML válido; Compose aplica el tinte. Sin imágenes generadas.
- Validador canónico completo: **167/167**, sin fallos ni omitidas;
  compile/assemble debug y lint correctos. Lint: 0 errores y 6 avisos en código
  o dependencias sin modificar (`GradleDependency` x4, `ModifierParameter`,
  `RedundantLabel`). Ambos APKs optimizados, incluido runner, correctos con R8.
- La primera ejecución quedó bloqueada por permisos de la caché externa de
  Gradle. Reintento con acceso autorizado: código 0, sin cambios de entorno.
- Evidencia ignorada: `.build-outputs/plan054/{full-validation.log,
  performance-build.log,lint-debug.xml}`. Diff revisado sin errores de whitespace.
- Sin instalación ni prueba visual física, conforme a la solicitud.
