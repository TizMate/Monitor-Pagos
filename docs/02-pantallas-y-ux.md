# 02 - Pantallas, UX y Funcionalidades

Diseño pensado para **operar con una sola mano**, de noche o bajo luces fuertes, con lectura en menos de 1 segundo.

---

## 1. Pantalla Principal: Monitor en Vivo
* **Barra superior fija:**
  * **Buscador numérico instantáneo:** Al tocar, abre teclado numérico; escribir `45` filtra al instante transferencias de `$45.000`.
  * **Filtros rápidos:** `Todos` | `Pendientes` | `Despachados`.
  * **Resumen rápido:** Total últimas 24h / cantidad de pagos.
* **Lista de transferencias (más reciente arriba):**
  * **Monto grande** en negrita (`$ 45.000`).
  * **Badge de canal con color:** Morado (`Nequi`), Amarillo (`Bancolombia`), Azul (`Bre-B / Llave`), Verde (`SMS`).
  * **Remitente** (según lo que entregue la notificación) y **hora exacta + tiempo transcurrido** (`20:14:05 · hace 10s`).
  * **Alerta de monto repetido:** Si llegaron dos pagos del mismo valor en menos de 2 minutos, muestra un aviso sutil (`⚠ Mismo monto reciente`) para evitar confusiones entre clientes.
  * **Botón grande `DESPACHAR`:** Un toque marca el pago como `✓ Despachado` (con hora de entrega), evitando que otra persona reclame con el mismo comprobante.

---

## 2. Pantalla: Finanzas e Historial

* **KPIs Principales:**
  * **Últimas 24 horas:** Total recaudado (`$`) y número de transferencias.
  * **Ticket promedio:** Promedio de envío por transferencia en el periodo seleccionado.
  * **Pico máximo:** Transferencia más alta y hora con mayor flujo.
* **Gráfica Histórica:**
  * **Eje X:** Fechas (selector: *Últimos 7 días*, *Últimos 30 días*, *Por meses* o *Por hora del día*).
  * **Eje Y:** Ingresos en pesos (`$`).
  * Al tocar una barra o punto de la gráfica, muestra el detalle de ese día (total, cantidad de pagos y promedio).
* **Desglose por Canal:**
  * Porcentaje y monto total recibido por Nequi, Bancolombia, Bre-B, etc.
* **Etiquetas de Evento / Partido (Opcional):**
  * Poder marcar un rango o día con nombre (ej. *"Junior vs Nacional"*) para comparar cuánto se vendió en cada evento.

---

## 3. Pantalla: Ajustes y Diagnóstico
* **Estado de permisos (Semáforo):**
  * Acceso a Notificaciones (`Activo / Pendiente`).
  * Optimización de batería desactivada (`OK / Revisar`).
  * Lectura de SMS (opcional).
* **Audio y Alertas:**
  * Activar/desactivar lectura por voz (*"Llegaron 45 mil pesos por Nequi"*).
  * Sonido corto de confirmación.
* **Herramientas y Respaldo:**
  * **Botón "Simular pago":** Genera una notificación de prueba para verificar voz y lista antes de un partido.
  * **Exportar historial (CSV):** Descarga todos los movimientos para abrir en Excel/Sheets.
  * **Registro crudo (Debug):** Lista de los últimos textos exactos de notificaciones recibidas para ajustar *parsers* si un banco cambia el formato de sus mensajes.
