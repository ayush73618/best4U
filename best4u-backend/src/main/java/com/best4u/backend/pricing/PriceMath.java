package com.best4u.backend.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

// All money in the app is BigDecimal rounded to 2 decimals through here, so a
// cart summary, a checkout total and a Razorpay charge can never differ by a paisa.
public final class PriceMath {
    private PriceMath() {}

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public static BigDecimal round2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    // The given percentage of an amount, rounded to 2 decimals.
    public static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    // List price after a sale discount in percent (null or 0 = no discount).
    public static BigDecimal salePrice(BigDecimal listPrice, Double discountPercent) {
        if (discountPercent == null || discountPercent <= 0) return round2(listPrice);
        return percentOf(listPrice, HUNDRED.subtract(BigDecimal.valueOf(discountPercent)));
    }
}
