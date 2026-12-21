package com.example.businessmanagement2.util

enum class QuantityUnit(val symbol: String, val decimalPlaces: Int) {
    UNIT("pcs", 0),
    KG("kg", 3),
    G("g", 1),
    L("L", 3),
    ML("mL", 0);

    companion object {
        fun fromString(value: String?): QuantityUnit {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: UNIT
        }
    }
}
