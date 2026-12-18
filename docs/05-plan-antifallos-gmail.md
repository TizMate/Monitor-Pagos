# 05 - Plan Anti-Fallos: Gmail en Tiempo Real, Anti-Phishing y Conciliación

## 1. Blindaje Anti-Phishing / Anti-Spoofing (Correos Falsos)
Cualquier persona puede enviar un correo falsificando el encabezado visual `From:` (*email spoofing*). Para impedir que un atacante inyecte ventas falsas en el Monitor:

1. **Solo lectura de `INBOX`:** Nunca se consulta la carpeta `Spam` ni `Promociones`.
2. **Lista blanca de dominios bancarios oficiales:** Solo se aceptan correos cuyo dominio real `From` pertenezca a entidades verificadas (`nequi.com.co`, `nequi.co`, `notificacionesbancolombia.com`, `bancolombia.com.co`, `davivienda.com`, `daviplata.com`, `bbva.com.co`, `wompi.co`).
3. **Verificación criptográfica `Authentication-Results` de Google:**
   * Se inspeccionan los encabezados `Authentication-Results` insertados por los servidores de Google.
   * Si el correo presenta `spf=fail`, `spf=softfail`, `dkim=fail` o `dmarc=fail`, se rechaza de inmediato.
   * Se exige al menos `dmarc=pass`, `dkim=pass` o `spf=pass` alineado con un dominio oficial.
   * Todo correo sospechoso queda bloqueado antes de entrar al Monitor o a Finanzas (y se registra en *Registro Crudo* como `BLOQUEADO_SEGURIDAD` para auditoría).

---

## 2. Parsing Estructurado de Correos (`notificaciones@nequi.com.co` y Bancos)
Para correos de Nequi Negocios (*"venta exitosa por $200"*) y alertas bancarias que incluyen campos estructurados (`Monto`, `Estado`, `Fecha`, `Pagador`, `Banco`, `Método de pago`):

1. **Validación obligatoria de Estado:** Si existe campo `Estado:` y es `pendiente`, `rechazada`, `declinada`, `fallida`, `anulada` o `reversada`, el correo se descarta. Solo pasan estados exitosos/aprobados (`exitosa`, `aprobada`, `completada`).
2. **Extracción por campos etiquetados + respaldo por frase:**
   * **Monto:** Prioriza `Monto:` / `Valor:` / `Total:` y respalda con expresiones como `venta exitosa por $200`.
   * **Pagador:** Extrae `Pagador:` / `Cliente:` / `Remitente:` antes de buscar patrones narrativos.
   * **Banco y Método de pago:** Lee `Banco:` y `Método de pago:` (ej. `QR Negocios`, `Bre-B`, `PSE`, `Bancolombia`), clasifica el canal principal y guarda el detalle completo en `paymentMethodDetail`.

---

## 3. Deduplicación Cruzada Inteligente (Push + Correo + SMS)
Si un pago genera tanto notificación Push en Nequi como correo en Gmail en segundos:
* **Misma fuente (Push + Push):** Nunca se suprimen entre sí si tienen distinto texto/remitente (permite dos clientes distintos pagando el mismo monto).
* **Fuentes distintas (Email vs Push/SMS):** Si dentro de los últimos **90 segundos** ya entró un pago con el mismo monto exacto y nombre compatible (o uno sin nombre), evita el doble registro y, si el correo aporta `sender` o `paymentMethodDetail` faltantes, **enriquece** el registro existente.

---

## 4. Continuidad Operativa 24/7
* **Servicio en primer plano sin límite de 6h en Android 15:** `GmailMonitorService` usa `foregroundServiceType="specialUse"` (evita el límite de 6 horas por día que Android 15 impone sobre `dataSync`) y maneja `onTimeout` de forma segura.
* **Supervivencia aunque cierren la app:** `onTaskRemoved` programa reactivación automática en 2 segundos vía `AlarmManager` y `PaymentNotificationListenerService.onListenerConnected()` verifica que el servicio siga activo.
* **Arranque automático al reiniciar:** `BootCompletedReceiver` reactiva `GmailMonitorService` tras un reinicio si la sincronización estaba encendida.
* **Reconexión inmediata ante cambio de red:** `ConnectivityManager.NetworkCallback` detecta cambios entre Wi-Fi y 4G/5G y reabre `IMAP IDLE` al instante sin esperar timeouts.
* **Pulso cada 20 minutos + WakeLock acotado:** Heartbeat `NOOP` cada 20 minutos (mínimo impacto en batería durante la noche/sueño) y `PARTIAL_WAKE_LOCK` de 10 segundos al despertar de `IDLE`.
* **Migración Room `v2 → v3`:** Se agrega `paymentMethodDetail` conservando todo el historial previo intacto.
