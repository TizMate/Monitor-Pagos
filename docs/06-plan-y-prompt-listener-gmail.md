# 06 - Diagnóstico, Plan de Mejora y Prompt Maestro (Listener de Notificaciones + Gmail)

## 1. Diagnóstico: ¿Por qué fallaba la captura de notificaciones de Gmail?

Tras auditar el ciclo de vida del servicio en Android (Xiaomi MIUI/HyperOS y Realme Android 15) y la estructura interna de las notificaciones de `com.google.android.gm`, se identificaron **4 causas raíz**:

1. **Desconexión silenciosa del `NotificationListenerService` al actualizar el APK:**
   * En Xiaomi y Realme, instalar un APK nuevo mata el proceso anterior y deja el servicio desvinculado, aunque `Settings.Secure` (`enabled_notification_listeners`) siga devolviendo `"Activo"`. La app mostraba un falso positivo en verde sin estar realmente conectada.
2. **Descarte prematuro por `FLAG_GROUP_SUMMARY`:**
   * Gmail agrupa conversaciones (por ejemplo, todos los correos de `notificaciones@nequi.com.co` con el mismo asunto) y publica actualizaciones con `FLAG_GROUP_SUMMARY` y `EXTRA_TEXT_LINES`. Descartar ese flag a ciegas hacía perder correos nuevos en hilos existentes.
3. **Estilos modernos de notificación no extraídos (`MessagingStyle` / `EXTRA_MESSAGES`):**
   * Dependiendo de la versión de Android y del agrupamiento, Gmail alterna entre `BigTextStyle`, `InboxStyle` (`EXTRA_TEXT_LINES`) y `MessagingStyle` (`EXTRA_MESSAGES`). Leer únicamente `EXTRA_TEXT` / `EXTRA_BIG_TEXT` dejaba cuerpos vacíos o incompletos.
4. **Filtro previo al `Registro Crudo`:**
   * Filtrar con `isRelevantEmail` antes de guardar en `raw_notifications` impedía ver en diagnóstico qué texto exacto (o redacción de contenido sensible de Android 15) estaba entregando Gmail.

---

## 2. Plan de Arquitectura e Implementación

1. **Reconexión automática y estado real en vivo (`PaymentNotificationListenerService`):**
   * Exponer `isListenerConnected: StateFlow<Boolean>` actualizado en `onListenerConnected()` y `onListenerDisconnected()`.
   * Ejecutar `requestRebind()` automáticamente al abrir la app o reiniciar el teléfono si el permiso está concedido pero el servicio no está vinculado.
   * Incorporar botón de **Reconexión forzada en 1 toque** (`setComponentEnabledSetting` `DISABLED → ENABLED` + `requestRebind`) en *Ajustes* y alerta visible en *Monitor* si el servicio se desconecta.
   * Escanear `activeNotifications` recientes (últimos 5 minutos) al reconectar para no perder pagos recibidos segundos antes.
2. **Extractor universal de payloads (`NotificationPayloadExtractor`):**
   * Extraer texto combinando sin pérdida: `EXTRA_TITLE`, `EXTRA_CONVERSATION_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, `EXTRA_SUMMARY_TEXT`, `EXTRA_SUB_TEXT`, `EXTRA_TEXT_LINES`, `NotificationCompat.MessagingStyle` (`EXTRA_MESSAGES`) y `tickerText`.
   * Ignorar únicamente notificaciones en curso (`FLAG_ONGOING_EVENT`) y resúmenes vacíos tipo *"2 mensajes nuevos"* sin detalle.
   * Soportar `com.google.android.gm`, `com.google.android.gm.lite`, `com.android.email` y `com.microsoft.office.outlook`.
3. **Visibilidad total en Diagnóstico + Deduplicación Gmail:**
   * Guardar en *Registro Crudo* toda notificación entrante de Gmail cuando el switch esté activo (detectando incluso si Android 15 ocultó contenido sensible en pantalla bloqueada).
   * Evitar duplicados cuando Gmail dispara par *notificación hija + resumen de grupo* en la misma ventana de 12 segundos para el mismo monto y remitente.
4. **Higiene y Seguridad del Proyecto (100% Offline, Cero Permiso `INTERNET`):**
   * Retirar dependencias y permisos de red (`INTERNET`, `FOREGROUND_SERVICE`, `android-mail`) que ya no se usan. Al no tener permiso de internet en `AndroidManifest.xml`, la app garantiza por sistema operativo que ningún dato financiero puede salir del teléfono.

---

## 3. Prompt Maestro Reutilizable (Ingeniería Android / Listener Anti-Fallos)

> **Rol y Objetivo:**
> Actúa como Ingeniero Senior Android (Kotlin + Jetpack Compose). Audita, corrige y blinda una aplicación de monitoreo de pagos en tiempo real basada en `NotificationListenerService` y `BroadcastReceiver` (SMS), diseñada para comercios de alto flujo en Colombia (Nequi, Bancolombia, Bre-B, Daviplata y notificaciones de correos bancarios vía Gmail).
>
> **Requisitos Técnicos Obligatorios:**
> 1. **Estado real del Listener y Auto-Rebind:** No confíes únicamente en `enabled_notification_listeners`. Mantén un `StateFlow<Boolean>` real desde `onListenerConnected`/`onListenerDisconnected`, ejecuta `requestRebind` al iniciar si está desconectado, ofrece reconexión por toggle de componente (`PackageManager.setComponentEnabledSetting`) para ROMs agresivas (Xiaomi MIUI/HyperOS, Realme ColorOS) y muestra una alerta accionable en la pantalla principal si el listener cae.
> 2. **Extracción completa de `StatusBarNotification`:** Extrae `CharSequence` seguros desde `EXTRA_TITLE`, `EXTRA_CONVERSATION_TITLE`, `EXTRA_TEXT`, `EXTRA_BIG_TEXT`, `EXTRA_TEXT_LINES`, `MessagingStyle` (`NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification`) y `tickerText`. No descartes `FLAG_GROUP_SUMMARY` si contiene líneas o mensajes con información de pago; ignora únicamente eventos `FLAG_ONGOING_EVENT`.
> 3. **Observabilidad sin puntos ciegos:** Registra en una tabla local de diagnóstico (`Room`, acotada a los últimos 150 eventos) todas las notificaciones provenientes de paquetes bancarios y Gmail antes del parser, indicando si fueron procesadas, ignoradas o si el sistema operativo ocultó contenido sensible.
> 4. **Parsing y Deduplicación en dos niveles:**
>    - Extrae montos en formato colombiano (`$ 45.000`, `430.000`, `te envió 100`, `Venta exitosa por $200`), remitente (`de NOMBRE`, `NOMBRE te envió`, `Pagador: NOMBRE`) y detalle de banco/método (`desde el banco X`, `Banco:`, `Método de pago:`), descartando egresos, códigos OTP y estados pendientes/rechazados.
>    - Aplica deduplicación exacta (5s), deduplicación de ráfaga Gmail resumen+hija (12s mismo monto/remitente) y deduplicación cruzada Push vs. Gmail (90s) enriqueciendo metadatos faltantes sin ocultar pagos distintos de dos clientes con el mismo monto.
> 5. **Privacidad y Verificación:** Opera 100% local sin permiso `INTERNET`. Incluye pruebas unitarias JUnit para extracción de estilos, parser, deduplicación y analítica de jornadas nocturnas, y verifica compilación limpia (`testDebugUnitTest`, `assembleDebug`, `assembleRelease`).
