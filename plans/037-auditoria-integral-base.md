# Plan 037: auditoría integral antes de nuevas funciones

Fecha: 2026-10-19. Solicitud: revisión completa y lista de hallazgos.

## Alcance autorizado

- Leer código vivo, recursos, configuración, pruebas, scripts y planes.
- Ejecutar verificaciones locales; pruebas diagnósticas e init scripts únicamente en `.build-outputs/audit-2026-10-19/`.
- Crear informe en `docs/auditoria-integral-2026-10-19.md`.
- Conservar todo cambio previo. Sin modificaciones de `app/src`, Gradle, catálogo, instalación en dispositivo, commit o push.

## Pasos

1. Inventariar estado y contrastar índice de deuda con implementación.
2. Auditar persistencia/migraciones, estado/navegación, calendario/gestos, ajustes, pruebas y construcción.
3. Ejecutar suite existente sin reutilizar resultado; excluir la captura de plantilla que escribe en `app/src/test/screenshots` y no aporta cobertura funcional.
4. Compilar debug, ejecutar lint y comprobar las variantes optimizadas si el entorno lo permite.
5. Reproducir hallazgos relevantes mediante pruebas aisladas y documentar evidencia, prioridad, solución sugerida y límites.

## STOP conditions

- Si hace falta modificar código de producto, esquema, dependencias o fuentes de prueba existentes: detener esa modificación y registrarla como propuesta.
- Si una comprobación requiere borrar datos, instalar APK o cambiar el dispositivo: no ejecutarla; documentar límite.
- Si hay cambios concurrentes en las rutas del informe/plan: preservar y revisar antes de escribir.
- No convertir bloqueos del entorno en fallos de producto ni resultados históricos en validación actual.

## Estado

DONE (diagnóstico). Informe: `docs/auditoria-integral-2026-10-19.md`. Suite seleccionada 86/86; cuatro probes aislados correctos; debug/lint/performance y runner compilados correctamente. Quince hallazgos priorizados. Sin correcciones de producto, commit o push.
