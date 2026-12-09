# 01 - Arquitectura Técnica

## Stack Tecnológico
* **Lenguaje:** Kotlin
* **Interfaz (UI):** Jetpack Compose (Material 3, modo oscuro de alto contraste)
* **Base de datos local:** Room (SQLite) — persistencia rápida y offline-first
* **Gráficas:** Vico (o Canvas nativo en Compose) para gráficas de barras/líneas de ingresos
* **Lectura en segundo plano:**
  * `NotificationListenerService` (notificaciones push de Nequi, Bancolombia, Daviplata, etc.)
  * `BroadcastReceiver` para SMS (opcional/configurable, útil para alertas SMS)
* **Voz:** `TextToSpeech` (TTS) nativo de Android para anunciar monto y canal sin mirar la pantalla

## Flujo de Datos (100% en el teléfono)

```text
[Notificación Push / SMS]
          │
          ▼
[NotificationListener / SMS Receiver]
          │  (filtra por paquete de app o remitente)
          ▼
[Parser de Texto (Regex / Reglas)]
          │  (extrae: monto, remitente, canal, fecha/hora, texto crudo)
          ▼
[Base de Datos Local (Room)]
          │
          ├──► [Monitor en Vivo] (lista en tiempo real + búsqueda + estado Despachado)
          ├──► [Motor TTS / Sonido] (aviso auditivo opcional)
          └──► [Módulo de Finanzas] (KPIs 24h, promedios, gráficas históricas)
```

## Consideraciones Críticas de Android
1. **Supervivencia en segundo plano:** La app debe guiar al usuario a desactivar la optimización de batería (*"Sin restricciones"*) para evitar que Android cierre el servicio durante un evento.
2. **Privacidad y seguridad:**
   * Todo se almacena localmente en el dispositivo; no se envían datos financieros a servidores externos.
   * La app no solicita claves, tokens ni credenciales bancarias.
3. **Deduplicación:** Si llega una notificación duplicada por el sistema operativo en el mismo segundo con el mismo contenido exacto, se ignora usando un hash temporal, pero **sí** se permiten dos pagos distintos del mismo monto (marcándolos con alerta visual de *"Monto repetido reciente"*).
4. **Respaldo de datos:** Exportación periódica en CSV/JSON para guardar en el teléfono o subir manualmente a Drive si se cambia de equipo.
