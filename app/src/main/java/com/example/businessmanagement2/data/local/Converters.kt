package com.example.businessmanagement2.data.local

import androidx.room.TypeConverter
import com.example.businessmanagement2.util.QuantityUnit
import java.math.BigDecimal

class Converters {
    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? {
        return value?.toPlainString()
    }

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal {
        return if (value.isNullOrBlank()) BigDecimal.ZERO else BigDecimal(value)
    }

    @TypeConverter
    fun fromQuantityUnit(unit: QuantityUnit?): String {
        return unit?.name ?: QuantityUnit.UNIT.name
    }

    @TypeConverter
    fun toQuantityUnit(value: String?): QuantityUnit {
        return QuantityUnit.fromString(value)
    }
}
