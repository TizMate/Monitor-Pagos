# Monitor de Pagos y Analítica Comercial (Android)

Aplicación Android nativa (100% offline-first) construida en **Kotlin + Jetpack Compose** para verificar transferencias bancarias entrantes en tiempo real (Nequi, Bancolombia, Bre-B, Daviplata y alertas SMS) en comercios de alto flujo, prevenir estafas por comprobantes falsos o repetidos y generar analítica financiera adaptada a jornadas nocturnas.

---

## El Problema Real
En comercios con alta concurrencia (eventos masivos, partidos, fines de semana), verificar transferencias abriendo manualmente las apps bancarias es lento, las sesiones caducan por inactividad y existe riesgo constante de fraude mediante aplicaciones falsas o capturas de pantalla reutilizadas.

## La Solución
Una aplicación autónoma instalada en el dispositivo receptor que:
1. **Captura en segundo plano** notificaciones push (`NotificationListenerService`) y SMS (`BroadcastReceiver`) sin depender de servidores externos ni credenciales bancarias.
2. **Extrae y clasifica** monto en pesos colombianos, remitente y canal (`Nequi`, `Bancolombia`, `Bre-B / Llave`, `Daviplata`, `SMS`, `Otros`) mediante reglas de parsing calibradas con mensajes reales.
3. **Presenta un Monitor en Vivo** de alto contraste diseñado para lectura rápida: auto-scroll al último pago, buscador por monto/nombre/banco, alerta de monto repetido reciente y confirmación de despacho (`DESPACHAR PEDIDO`) para evitar entregas duplicadas.
4. **Ofrece Analítica Financiera real** con jornadas nocturnas configurables (ej. 4:00 PM a 5:00 AM cruzando medianoche), etiquetas de eventos/partidos con ranking comparativo, comparativa semanal, análisis histórico de horas pico y top remitentes del mes.

---

## Stack Tecnológico
* **Lenguaje:** Kotlin
* **UI:** Jetpack Compose + Material 3 (modo oscuro de alto contraste)
* **Persistencia:** Room (SQLite) con migración explícita (`v1 → v2`)
* **Reactividad:** Kotlin Coroutines & `StateFlow`
* **Servicios Android:** `NotificationListenerService`, `BroadcastReceiver` (SMS), `TextToSpeech` (TTS)
* **Gráficas:** `Canvas` nativo en Jetpack Compose
* **Testing:** JUnit 4 (pruebas unitarias de parser, jornadas nocturnas y analítica)

---

## Estructura del Proyecto
* `app/src/main/java/com/licorera/pagosmonitor/parser/` — Clasificación de canales y extracción de montos/remitentes.
* `app/src/main/java/com/licorera/pagosmonitor/service/` — Servicios en segundo plano (notificaciones, SMS, procesador de ingresos y voz TTS).
* `app/src/main/java/com/licorera/pagosmonitor/data/` — Entidades Room, DAOs, migraciones y preferencias.
* `app/src/main/java/com/licorera/pagosmonitor/analytics/` — Lógica pura de jornadas nocturnas (`BusinessShiftHelper`) y métricas (`FinanceAnalytics`).
* `app/src/main/java/com/licorera/pagosmonitor/ui/` — ViewModel, tema accesible y pantallas (`LiveMonitorScreen`, `FinanceScreen`, `SettingsScreen`).
* `docs/` — Documentación de arquitectura, UX, formatos reales de notificaciones y roadmap.

---

## Cómo Compilar y Probar
1. Clonar el repositorio y abrir en **Android Studio** (SDK 35, JDK 17).
2. Ejecutar pruebas unitarias y compilación debug:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
3. *(Opcional para APK Release firmado)* Copiar `keystore.properties.example` a `keystore.properties` con tus credenciales de firma y ejecutar `./gradlew assembleRelease`.
