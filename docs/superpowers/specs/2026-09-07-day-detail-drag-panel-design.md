# Diseño: Panel detalle del día arrastrable 1:1

Fecha: 2026-09-07
Estado: Aprobado por usuario, pendiente plan de implementación

## Problema

La tarjeta del día es fija (320dp) con mostrar/ocultar animado
(`AnimatedVisibility`, umbrales 80px cierre / -60px apertura).
El cambio es por salto al soltar, no sigue al dedo.

## Objetivo

- Arrastrar la tarjeta con el dedo 1:1, con snap suave.
- 3 paradas: Oculto (barrita 48dp) / Normal (320dp, la actual) / Expandido (~70%).
- El calendario se encoge/estira en vivo durante el arrastre.
- Al tocar días la altura no cambia (anti-brinco ya logrado, intacto).
- Suavidad ante todo.

## Decisión

Opción A: panel con anclas (`anchoredDraggable` Foundation).
Descartados B (BottomSheet Material3: flota por encima, no encoge el calendario)
y C (offset manual + snap casero: tieso, velocity a mano).

## Arquitectura

- Solo rama teléfono (`MainScreen.kt:300-329`). Tablet (>=600dp) sin cambios.
- 3 anclas medidas en px en runtime: Oculto=48dp, Normal=320dp,
  Expandido=70% de altura disponible. Estado inicial Normal.
- Layout: calendario `weight(1f)` arriba, leyenda fija, panel abajo con altura =
  ancla + desplazamiento del dedo. Sin `AnimatedVisibility` para la tarjeta;
  la barrita colapsada es el ancla Oculto del mismo panel.
- Toque en días / ViewModel / eventos / feriados / pagos: sin cambios.

## Gestos y scroll

- Handle superior y encabezado de fecha arrastran el panel 1:1.
- Snap al soltar a la parada más cercana (posición + velocidad; fling puede
  saltar dos paradas). Tap en barrita = ir a Normal.
- Scroll interno solo en Expandido; en Normal/Oculto el gesto vertical es del
  panel. Sin pelea con el pager horizontal de meses (eje distinto).

## Estados

- Estado del panel en composable con `rememberSaveable` (sobrevive rotación).
- `isDayPanelVisible` se mapea a Oculto vs resto, misma API externa.
- FAB agregar: visible en Normal y Oculto (offset 64dp actual), oculto en
  Expandido.

## Testing

- Unit: ancla→altura y snap (posición + velocidad → parada).
- UI: drag arriba Normal→Expandido, drag abajo→Oculto, tap en día no mueve
  panel, selector de mes intacto.
- Manual: arrastre lento 1:1, soltar a medias hace snap, fling salta paradas,
  calendario en vivo sin tirones.

## Alcance

Solo interacción del panel en teléfono. No cambia cálculo de turnos, contenido
de la tarjeta, ni vista tablet.
