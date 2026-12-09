package com.licorera.pagosmonitor.parser

enum class PaymentChannel(val displayName: String) {
    NEQUI("Nequi"),
    BANCOLOMBIA("Bancolombia"),
    BRE_B("Bre-B / Llave"),
    DAVIPLATA("Daviplata"),
    SMS("SMS"),
    OTRO("Otros");

    companion object {
        fun fromName(name: String): PaymentChannel {
            return entries.firstOrNull {
                it.name.equals(name, ignoreCase = true) ||
                    it.displayName.equals(name, ignoreCase = true) ||
                    (name.equals("Otro", ignoreCase = true) && it == OTRO)
            } ?: OTRO
        }
    }
}
