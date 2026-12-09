# 04 - Roadmap de Desarrollo

## Fase 1: Base del Proyecto y Lector (MVP)
- [ ] Configurar proyecto Android (Kotlin + Jetpack Compose + Room).
- [ ] Implementar `NotificationListenerService` y pantalla de permisos / batería.
- [ ] Crear pantalla de **Registro Crudo** y botón **Simular pago** para capturar muestras reales de Nequi/Bancolombia/SMS.
- [ ] Construir *parsers* iniciales con pruebas unitarias (montos con puntos, comas, sin decimales, etc.).

## Fase 2: Monitor en Vivo (Operación en Hora Pico)
- [ ] Lista en tiempo real ordenada por llegada (modo oscuro alto contraste).
- [ ] Buscador numérico rápido por monto.
- [ ] Filtros (`Todos`, `Pendientes`, `Despachados`) y botón `Despachar`.
- [ ] Alerta visual de monto repetido reciente.
- [ ] Aviso por voz (TTS) y sonido configurable.

## Fase 3: Finanzas, Estadísticas e Historial
- [ ] Cálculo de KPIs: últimas 24 horas, ticket promedio, cantidad de transferencias y pico máximo.
- [ ] Gráfica histórica (Eje X: fechas/horas, Eje Y: ingresos `$`) con selector de rango (7d, 30d, meses).
- [ ] Desglose por canal (Nequi, Bancolombia, Bre-B).
- [ ] Etiquetas de eventos/partidos (opcional).

## Fase 4: Pulido y Respaldo
- [ ] Exportación a CSV (compatibilidad con Excel).
- [ ] Pruebas reales en campo durante jornada normal y día de partido.
