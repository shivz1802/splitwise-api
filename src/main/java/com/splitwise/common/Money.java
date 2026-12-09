package com.splitwise.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The single place that defines how money is scaled and rounded in this system. */
public final class Money {

    /** Group currencies are limited to 2 decimal places in v1 (no JPY/KWD). */
    public static final int SCALE = 2;

    /** Banker's rounding: no systematic upward bias across many operations. */
    public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    private Money() {
    }

    /**
     * Returns the value at scale 2, or rejects it if that would require rounding.
     * We never silently round what a user typed: 10.005 is an error, not 10.00.
     */
    public static BigDecimal requireExactCents(BigDecimal value, String fieldName) {
        try {
            return value.setScale(SCALE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw ApiException.badRequest(fieldName + " must have at most " + SCALE + " decimal places");
        }
    }
}
