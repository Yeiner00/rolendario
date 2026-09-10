# Plan 016: Panel del día con follow-finger fluido

> **Executor instructions**: Follow this plan step by step. Run every
> verification command and confirm the expected result before moving to the
> next step. If anything in the "STOP conditions" section occurs, stop and
> report — do not improvise. When done, update the status row for this plan
> in `plans/README.md` — unless a reviewer dispatched you and told you they
> maintain the index.
>
> **Drift check (run first)**: `git diff --stat HEAD -- app/src/main/java/com/example/ui/screens/DayPanelSection.kt app/src/main/java/com/example/ui/screens/MainScreen.kt app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt`
> If any in-scope file changed since this plan was written, compare the
> "Current state" excerpts against the live code before proceeding; on a
> mismatch, treat it as a STOP condition.

## Status

- **Priority**: P1
- **Effort**: S
- **Risk**: MEDIUM (toca gesto visible; riesgo de recomposición por frame si se hace mal)
- **Depends on**: none
- **Category**: fix (fluidez gesto)
- **Planned at**: commit `8f88ef2`, 2026-09-08

## Why this matters

Reporte: "cuando llevo con el dedo y subo los detalles del día, es torpe completamente".
Root cause confirmado por lectura estática + `git show d1cf4ae`:

- `d1cf4ae` introdujo a propósito "altura discreta por anchor (sin follow-finger por frame)" para quitar jank del pager.
- Efecto colateral: el dedo se mueve y el panel NO se mueve hasta cruzar el umbral (`positionalThreshold = 0.5 * distance` ≈ 136dp entre Hidden 48dp y Normal 320dp) y solo entonces salta con `animateDpAsState(tween 150ms)`.
- Doble animación encimada: `AnchoredDraggableState(snapAnimationSpec = tween 150ms)` en `MainScreen.kt:125` + `animateDpAsState(tween 150ms)` en `DayPanelSection.kt:99-103`. El offset del gesto se ignora por completo (ningún `offset`/`requireOffset` leído para layout — verificado por grep: solo se leen `targetValue`/`settledValue`).
- Resultado percibido como "lag + animación torpe": cero feedback visual durante el arrastre, luego salto.

Referencia que sí funciona: `HorizontalPager` del mismo `MainScreen` sigue al dedo 1:1 porque su offset interno pilota el layout. El panel debe hacer lo mismo.

## Current state

`DayPanelSection.kt:94-103` (altura discreta, IGNORA el dedo):

```kotlin
val panelTargetHeight = when (panelDragState.targetValue) {
    DayPanelAnchor.Hidden -> 48.dp
    DayPanelAnchor.Normal -> 320.dp
    DayPanelAnchor.Expanded -> (contentMaxHeight * 0.7f).coerceAtLeast(384.dp)
}
val panelHeight by animateDpAsState(
    targetValue = panelTargetHeight,
    animationSpec = tween(durationMillis = 150),
    label = "panelHeight"
)
```

`DayPanelSection.kt:104-113` (gesto detectado pero offset nunca aplicado al layout):

```kotlin
Box(
    modifier = Modifier
        .fillMaxWidth()
        .height(panelHeight)
        .clipToBounds()
        .anchoredDraggable(state = panelDragState, orientation = Orientation.Vertical, reverseDirection = true)
```

`MainScreen.kt:120-129` (snap 150ms correcto, NO tocar duración):

```kotlin
val panelDragState = remember(density, reducedMotion) {
    AnchoredDraggableState(
        initialValue = DayPanelAnchor.Normal,
        positionalThreshold = { distance -> distance * 0.5f },
        velocityThreshold = { with(density) { 100.dp.toPx() } },
        snapAnimationSpec = if (reducedMotion) tween(durationMillis = 0) else tween(durationMillis = 150),
        ...
```

`MainScreen.kt:145` + `:131-142`: solo lee valores discretos (`targetValue`/`settledValue`) — CORRECTO, así el grid no se recompone por frame. NO añadir lectura de `offset` en `MainScreen`.

`DayPanelAnchors.kt:4-5`: helpers puros `panelHeightForAnchor` + `targetAnchor` (testeados en `DayPanelAnchorsTest`, 4 tests). NO cambiar thresholds en este plan.

Tests que protegen la zona: `MainScreenCalendarStabilityTest` (6 tests: `drag panel up expands it`, `hidden panel shows only pull tab`, `tap day keeps panel height stable`, tags `day_detail_panel`/`day_panel_handle`/`month_pager`). NO renombrar tags ni firmas públicas.

## Commands you will need

| Purpose | Command (Windows) | Expected on success |
|---------|-------------------|---------------------|
| Compile | `.\gradlew.bat :app:compileDebugKotlin` | exit 0 |
| Anchors unit | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.calendar.DayPanelAnchorsTest"` | exit 0 (4 tests) |
| UI estabilidad | `.\gradlew.bat :app:testDebugUnitTest --tests "com.example.ui.screens.MainScreenCalendarStabilityTest"` | exit 0 (6 tests) |
| Suite | `.\gradlew.bat :app:testDebugUnitTest` | exit 0 (38 tests) |

`$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` y `$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` si Gradle lo pide (ver `AGENTS.md`).

## Scope

**In scope** (autoriza tocar `app/src` SOLO estos archivos):

- `app/src/main/java/com/example/ui/calendar/DayPanelAnchors.kt` — añadir helper puro `heightForOffset` (clamp) si se necesita para testear.
- `app/src/main/java/com/example/ui/screens/DayPanelSection.kt` — pilotar altura desde `panelDragState.offset`, eliminar `animateDpAsState`, estabilizar lambda `onRequestClose` con `remember` + keys explícitas.
- `app/src/test/java/com/example/ui/calendar/DayPanelAnchorsTest.kt` — 1-2 tests nuevos del helper de clamp (failing-first).

**Out of scope** (NO tocar):

- Duraciones: `tween 150ms` panel / `400ms` navegación (convención `AGENTS.md`).
- Thresholds (`positionalThreshold 0.5`, `velocityThreshold 100.dp`), `reverseDirection`, anchors, `DayPanelAnchors.targetAnchor`.
- `MainScreen.kt` salvo que compile exija un import (NO leer `offset` ahí; el grid no debe recomponerse por frame).
- `DayDetailPanel.kt` (contenido ya barato: `remember` + elevation 0 + sin borders), `MonthPager.kt`, `*.kts`, `*.toml`, Room/DB, dependencias podadas, tags de test.
- Features retiradas: vacaciones, eventos, sync calendario, pagos, Gemini.

## Git workflow

- Branch: `fix/016-panel-follow-finger`
- Commits: `fix: panel sigue al dedo vía offset (quita doble tween)` (una sola área). Tests en el mismo commit o `test: ...` separado si el reviewer lo prefiere.
- Do NOT push ni abrir PR salvo indicación.

## Steps

### Step 1: Test failing-first del helper puro (TDD, sin tocar UI aún)

Añade a `DayPanelAnchors.kt` (o úsalo inline si prefieres no añadir API):

```kotlin
fun heightForOffset(offsetPx: Float, hiddenPx: Float, normalPx: Float, expandedPx: Float): Float =
    offsetPx.coerceIn(minOf(hiddenPx, expandedPx), maxOf(hiddenPx, expandedPx))
```

Tests nuevos en `DayPanelAnchorsTest.kt`:

- `offset dentro de rango se devuelve tal cual` (p.ej. 200f entre 48f y 700f → 200f).
- `offset fuera de rango se clampéa` (0f → 48f; 5000f → expanded).

**Verify**: anchors unit en rojo antes del helper, verde después. Si ya existe lógica equivalente, reutilízala y documenta por qué no hizo falta el helper (no inventes API muerta).

### Step 2: Pilotar altura desde `offset` y quitar la doble animación

En `DayPanelSection.kt`, reemplaza el bloque `panelTargetHeight` + `animateDpAsState` por:

```kotlin
val hiddenPx = ... // ya existe
val normalPx = ... // ya existe
val expandedPx = ... // ya existe
val anchorPxForTarget = when (panelDragState.targetValue) {
    DayPanelAnchor.Hidden -> hiddenPx
    DayPanelAnchor.Normal -> normalPx
    DayPanelAnchor.Expanded -> expandedPx
}
val dragOffset = panelDragState.offset // NaN hasta que updateAnchors corre
val heightPx = if (dragOffset.isNaN()) anchorPxForTarget
    else dragOffset.coerceIn(minOf(hiddenPx, expandedPx), maxOf(hiddenPx, expandedPx))
val panelHeight = with(density) { heightPx.toDp() }
```

Notas obligatorias:

- NO uses `animateDpAsState` aquí: el settle lo anima `AnchoredDraggableState.snapAnimationSpec` (150ms, ya respeta `reducedMotion`). Doble tween = lag percibido.
- `density` ya está en scope (`LocalDensity.current` línea 76); usa `with(density)` — no crees otro `remember`.
- `hiddenPx/normalPx/expandedPx` ya se calculan arriba; reutilízalos, no recalcules.
- Mantén `reverseDirection = true` y los anchors tal cual. Si al probar en dispositivo el arrastre va invertido (subir encoge), es STOP (ver abajo), no lo "arregles" invirtiendo a ciegas.
- Estabiliza la lambda que hoy se recrea por frame:

```kotlin
val onCloseToHidden = remember(panelScope, panelDragState) {
    { panelScope.launch { panelDragState.animateTo(DayPanelAnchor.Hidden) } }
}
```

y pásala como `onRequestClose = onCloseToHidden`. `remember` SIEMPRE con keys explícitas (convención `AGENTS.md`).

**Verify**: `compileDebugKotlin` verde. `DayPanelSection` recompone por frame SOLO él (esperado y barato); `MainScreen` NO debe leer `offset`.

### Step 3: Verificar que el contenido sigue siendo barato y skipeable

No cambies `DayDetailPanel` salvo lo estrictamente necesario para skipear:

- Sus cálculos ya están en `remember(selectedDate, ...)` — verifícalo visualmente, no los toques.
- Si `DayDetailPanel` recompone por frame en un profiler/manual, la causa casi seguro es una lambda inestable desde `DayPanelSection` (ya fijada en Step 2) o un `Modifier` inestable — no añadas `remember` a ciegas; mide primero.
- `scrollEnabled = isPanelExpanded` se queda (evita pelea gesto-vs-scroll en Normal).

**Verify**: UI estabilidad (6 tests) verde. En particular deben seguir pasando `drag panel up expands it` (swipeUp 500ms → altura crece) y `hidden panel shows only pull tab` (swipeDown → aparece `day_panel_handle` y desaparece `day_detail_panel`).

### Step 4: Verificación manual en dispositivo + suite completa

- En teléfono físico: arrastra lento desde la pestaña/handle hacia arriba — el panel debe seguir al dedo 1:1 sin saltos; suelta a mitad → hace snap al stop más cercano en ~150ms; fling fuerte arriba → salta un stop; fling abajo → colapsa; con "Quitar animaciones" activado → snap instantáneo (reducedMotion ya cableado en `MainScreen`).
- Tablet/landscape (`isExpandedWidth`): sin cambios — ese branch no usa `panelDragState`.
- Corre la suite completa (38 tests).

**Verify**: suite verde + checklist manual OK. Si no hay dispositivo a mano, declara "verificación manual pendiente en dispositivo" en el reporte — no la inventes.

## Test plan

- Nuevos: 1-2 unit tests puros del clamp de offset (rápidos, sin Robolectric).
- Red existente: `DayPanelAnchorsTest` (4) + `MainScreenCalendarStabilityTest` (6) + suite (38). No renombrar tags (`day_detail_panel`, `day_panel_handle`, `month_pager`, `calendar_grid`, `today_button`, `settings_button`).
- No añadir tests de animación con `advanceTimeBy` ni esperas arbitrarias (`condition-based-waiting` si hiciera falta; no es el caso).

## Done criteria

- [ ] El panel sigue al dedo durante el arrastre (altura = `offset`, no `targetValue` + `animateDpAsState`).
- [ ] Cero `animateDpAsState`/`animate*AsState`残留 en `DayPanelSection` para la altura; el snap usa el `snapAnimationSpec tween(150ms)` existente (0ms con reducedMotion).
- [ ] `remember` nuevos con keys explícitas; `MainScreen` no lee `offset` (el grid no recompone por frame).
- [ ] Suite `testDebugUnitTest` verde (38 + nuevos); tags y firmas intactos; `tween` no cambiado.
- [ ] Solo archivos in-scope; fila 016 DONE en `plans/README.md`.

## STOP conditions

- `drag panel up expands it` o `hidden panel shows only pull tab` fallan tras el cambio → revierte el Step 2 y reporta (no los "arregles" cambiando thresholds, duraciones ni gestos del test).
- El arrastre va invertido (subir encoge / bajar expande) → para; no inviertas `reverseDirection` sin evidencia (anota offset inicial/final y dirección del `swipeUp` del test).
- `panelDragState.offset` es `NaN` persistente (panel colapsado a 0 o crash en `toDp`) → para; el fallback a `anchorPxForTarget` debería cubrir el frame previo a `updateAnchors`, si no, reporta el stack.
- Aparece jank nuevo en el pager/grid (frames perdidos al arrastrar el panel) → para y reporta; no añadas `beyondViewportPageCount`, cachés ni batching en este plan (fue el trade-off que causó el bug).
- Cualquier tentación de tocar `*.kts`, `*.toml`, Room/DB, `MainViewModel`, dependencias podadas o features retiradas → fuera de scope, para y reporta.
- El diff muestra cambios de textos, colores, tamaños de stops (48/320/70%) o duraciones → revierte ese hunk; este plan es solo follow-finger + quitar doble animación.

## Maintenance notes

- De aquí en adelante: la altura del panel es SIEMPRE función de `offset` (fluido) + anchors discretos para el settle. No reintroducir `animate*AsState` para la altura sin un plan que mida frames.
- Si vuelve el jank del pager, perfilar antes de sacrificar follow-finger: el coste real está en el contenido (`DayDetailPanel` debe seguir skipeable), no en leer `offset`.
- Revisor: `git diff -- app/src/main/java/com/example/ui/screens/DayPanelSection.kt` debe mostrar: fuera `animateDpAsState`, dentro lectura de `offset` + `coerceIn` + `remember(keys)` en la lambda. Nada más.
