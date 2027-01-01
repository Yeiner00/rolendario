# Cómo contribuir a Rolendario

[Inicio](README.md) · [Guía técnica](docs/desarrollo.md) · [Incidencias](https://github.com/Yeiner00/rolendario/issues)

Puedes participar en español o inglés. English reports and pull requests are welcome.

[Guía técnica en inglés](docs/development.md) · [Security / Informes privados de seguridad](SECURITY.md)

## Errores y sugerencias

Busca primero si alguien ya informó del problema. Si hay una incidencia abierta, añade allí los detalles que falten. Para un caso nuevo, [elige una plantilla](https://github.com/Yeiner00/rolendario/issues/new/choose).

- Si un turno aparece en una fecha incorrecta, incluye un ciclo de ejemplo y su fecha de inicio. Por ejemplo, dos días, dos noches y cuatro libres desde el 1 de marzo.
- Si falla un aviso, indica la versión de Android, la zona horaria y las horas programada y recibida.
- Usa datos ficticios. Oculta nombres, horarios reales, notas y notificaciones antes de compartir capturas.

## Código y documentación

1. Crea una copia del repositorio en GitHub y una rama a partir de `main`.
2. Limita cada propuesta a un cambio. Para una función grande, conviene comentar antes el caso de uso en una incidencia.
3. Si cambias la interfaz, revisa los textos en español e inglés y comprueba que los días y las marcas se lean con letra grande. Si corriges un cálculo, añade una prueba que reproduzca el caso.
4. Para cambios en Android, usa JDK 21 y Android SDK 37.1. Ejecuta las comprobaciones desde la raíz del proyecto.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

En Windows usa `.\gradlew.bat`. Consulta la [guía técnica](docs/desarrollo.md) para configurar el entorno o actualizar feriados y pagos.

Si solo cambias documentación, revisa los enlaces, las imágenes y la coherencia entre ambos README.

## Enviar la propuesta

Abre un pull request hacia `main`. Explica qué cambia, cómo lo probaste y qué quedó sin comprobar. Incluye la incidencia relacionada si existe. Deja fuera claves de firma, archivos locales y datos personales.
