package com.example.dukapos.service;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class UnitConversionService {

    public static final int STOCK_SCALE = 3;
    public static final int CONVERSION_SCALE = 6;

    public BigDecimal convertToBase(BigDecimal quantity, String inputUnit, String baseUnit) {
        if (quantity == null) return BigDecimal.ZERO.setScale(STOCK_SCALE, RoundingMode.HALF_UP);
        String in = inputUnit != null ? inputUnit.toUpperCase().trim() : "UNIT";
        String base = baseUnit != null ? baseUnit.toUpperCase().trim() : "UNIT";

        BigDecimal result;
        if (in.equals(base)) {
            result = quantity;
        } else if (in.equals("KG") && base.equals("G")) {
            result = quantity.multiply(new BigDecimal("1000"));
        } else if (in.equals("G") && base.equals("KG")) {
            result = quantity.divide(new BigDecimal("1000"), CONVERSION_SCALE, RoundingMode.HALF_UP);
        } else if (in.equals("L") && base.equals("ML")) {
            result = quantity.multiply(new BigDecimal("1000"));
        } else if (in.equals("ML") && base.equals("L")) {
            result = quantity.divide(new BigDecimal("1000"), CONVERSION_SCALE, RoundingMode.HALF_UP);
        } else {
            throw new IllegalArgumentException("Incompatible units: cannot convert from " + inputUnit + " to " + baseUnit);
        }

        return result.setScale(STOCK_SCALE, RoundingMode.HALF_UP);
    }
}
