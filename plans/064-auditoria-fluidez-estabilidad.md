# Plan 064: auditoría de fluidez y estabilidad

Fecha: 2026-10-22. Solicitud: auditoría completa y búsqueda de mejoras para que
la app se sienta fluida y sólida.

## Alcance

- Diagnóstico de código actual, gestos, dibujo, ciclo de vida, restauración,
  persistencia, notas/avisos, compatibilidad, pruebas y medición de rendimiento.
- Lectura del índice y del estado reconciliado de 038; distinguir antecedentes
  históricos de evidencia actual.
- Ejecutar `Validate-Project.ps1 -Offline -IncludePerformance`, conservar los
  resultados en `.build-outputs/audit-064-20261022/` y consultar dispositivos
  conectados sin instalar APKs ni modificar datos.
- Crear informe en `docs/auditoria-fluidez-estabilidad-2026-10-22.md` con
  hallazgos priorizados, evidencia, propuestas acotadas y límites de validación.
- Este plan autoriza solo documentación y diagnósticos locales. No autoriza
  cambios en `app/src`, Gradle, versiones, datos, instalaciones, commits o push.

## Estado inicial

HEAD: `7799535`. Cambios previos conservados: `DayDetailPanel.kt`,
`DayDetailHeaderTest.kt`, `plans/README.md` y plan 063 sin seguimiento.
La auditoría incluye el código de trabajo actual, no solo el commit.

## STOP conditions

- Conflicto con trabajo concurrente: preservar los cambios y detener la
  operación que pudiera sobrescribirlos.
- Error de entorno/caché/dispositivo: registrar el límite sin atribuirlo al
  producto; no borrar datos ni modificar ajustes globales para forzar pruebas.
- Necesidad de instalar, migrar datos o cambiar código: documentar la propuesta
  sin ejecutarla en esta auditoría.
- No presentar builds o tests JVM como evidencia de FPS. Sin perfil físico
  actual y comparable, los posibles costes de dibujo siguen siendo hipótesis.

## Estado

DONE en el alcance de auditoría de código y validación automatizada. Informe:
`docs/auditoria-fluidez-estabilidad-2026-10-22.md`.

- Suite existente: 180/180; Kotlin/debug/lint y ambos APKs performance correctos.
- Lint: 0 errores, 7 advertencias.
- Diagnósticos externos en `.build-outputs/audit-064-20261022/diagnostic-src/`,
  incorporados solo mediante init script: 7 casos, 1 control correcto y 6 fallos
  que reproducen cinco hallazgos. No se modificaron `app/src` ni Gradle.
- Se verificó con ADB que no hay dispositivo conectado. No se ejecutó medición
  física; el informe distingue hallazgos reproducidos, oportunidades y límites.
- Cambios previos conservados; sin instalación, commit ni push.
