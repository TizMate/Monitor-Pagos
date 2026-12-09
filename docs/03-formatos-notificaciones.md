# 03 - Formatos de Notificaciones (Calibración de Parsers)

Para que la app extraiga correctamente **Monto**, **Remitente** y **Canal**, necesitamos documentar los textos exactos que llegan al celular receptor.

> **Nota:** Muchas apps bancarias cambian levemente la redacción entre versiones. El módulo de **Registro Crudo** dentro de la app permitirá copiar estos textos fácilmente.

## Plantilla de Muestras Reales

### 1. Nequi (`com.nequi.MobileApp` / Nequi Negocios)
* **Paquete:** `com.nequi.MobileApp`
* **Texto real capturado:** `AURI CRUZATE te envió 100, lo mejor!` (monto sin `$` cuando es menor a 1.000, nombre en mayúsculas antes de `te envió`).
* **Campos extraíbles:** Monto (`100`), Remitente (`AURI CRUZATE`).

### 2. Bancolombia (`com.todo1.mobile` / Mi Bancolombia)
* **Paquete:** *(por confirmar en dispositivo)*
* **Título ejemplo:** *(pendiente)*
* **Texto ejemplo:** *(pendiente)*
* **Campos extraíbles:** Monto, Origen/Cuenta.

### 3. Bre-B / Llaves / SMS
* **Remitente SMS:** *(ej. código corto de Nequi/Bancolombia)*
* **Texto ejemplo:** *(pendiente)*
* **Campos extraíbles:** Monto, Llave/Canal, Remitente.

### 4. Pagos sin notificación (Casos conocidos)
* **Bancolombia → Nequi:** En ocasiones no dispara notificación push y debe verificarse directamente en la app de Nequi.
