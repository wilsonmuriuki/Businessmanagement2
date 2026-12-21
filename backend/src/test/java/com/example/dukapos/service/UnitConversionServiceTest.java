package com.example.dukapos.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

public class UnitConversionServiceTest {

    private final UnitConversionService service = new UnitConversionService();

    @Test
    void testSharedConversionVectors() {
        // Vector 1: 1.5 KG -> KG = 1.500
        assertEquals(0, new BigDecimal("1.500").compareTo(service.convertToBase(new BigDecimal("1.5"), "KG", "KG")));

        // Vector 2: 500 G -> KG = 0.500
        assertEquals(0, new BigDecimal("0.500").compareTo(service.convertToBase(new BigDecimal("500"), "G", "KG")));

        // Vector 3: 0.25 KG -> G = 250.000
        assertEquals(0, new BigDecimal("250.000").compareTo(service.convertToBase(new BigDecimal("0.25"), "KG", "G")));

        // Vector 4: 250 ML -> L = 0.250
        assertEquals(0, new BigDecimal("0.250").compareTo(service.convertToBase(new BigDecimal("250"), "ML", "L")));

        // Vector 5: 2 L -> ML = 2000.000
        assertEquals(0, new BigDecimal("2000.000").compareTo(service.convertToBase(new BigDecimal("2"), "L", "ML")));

        // Vector 6: 1 UNIT -> UNIT = 1.000
        assertEquals(0, new BigDecimal("1.000").compareTo(service.convertToBase(new BigDecimal("1"), "UNIT", "UNIT")));
    }

    @Test
    void testUnsupportedIncompatibleUnitsThrowError() {
        Exception exception = assertThrows(IllegalArgumentException.class, () -> service.convertToBase(new BigDecimal("1"), "KG", "L"));
        assertTrue(exception.getMessage().contains("Incompatible units"));
    }
}
