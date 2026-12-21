package com.example.businessmanagement2.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class BigDecimalFormattingTest {

    @Test
    fun testFormatKes() {
        val amount = BigDecimal("1234567.89")
        val formattedWithSymbol = BigDecimalFormatting.formatKes(amount, true)
        assertEquals("KES 1,234,567.89", formattedWithSymbol)

        val formattedWithoutSymbol = BigDecimalFormatting.formatKes(amount, false)
        assertEquals("1,234,567.89", formattedWithoutSymbol)

        val nullAmount: BigDecimal? = null
        assertEquals("KES 0.00", BigDecimalFormatting.formatKes(nullAmount, true))
    }

    @Test
    fun testFormatQuantity() {
        val qtyKg = BigDecimal("2.500")
        assertEquals("2.500 kg", BigDecimalFormatting.formatQuantity(qtyKg, QuantityUnit.KG))

        val qtyPcs = BigDecimal("12")
        assertEquals("12 pcs", BigDecimalFormatting.formatQuantity(qtyPcs, QuantityUnit.UNIT))

        val qtyMl = BigDecimal("500")
        assertEquals("500 mL", BigDecimalFormatting.formatQuantity(qtyMl, QuantityUnit.ML))
    }

    @Test
    fun testParseBigDecimal() {
        assertEquals(BigDecimal("1234.56"), BigDecimalFormatting.parseBigDecimal("1,234.56"))
        assertEquals(BigDecimal.ZERO, BigDecimalFormatting.parseBigDecimal(""))
        assertEquals(BigDecimal.ZERO, BigDecimalFormatting.parseBigDecimal(null))
    }
}
