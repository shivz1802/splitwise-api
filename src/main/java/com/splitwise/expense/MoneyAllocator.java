package com.splitwise.expense;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import com.splitwise.common.Money;

/**
 * Splits money without creating or destroying a single cent.
 *
 * Naive rounding fails: 100.00 / 3 = 33.33 each = 99.99, a cent vanished. Instead we work in whole
 * cents (a long) and hand out the leftover cents deliberately: the "largest remainder" method.
 * Invariant: the returned parts ALWAYS sum to exactly the total.
 */
public final class MoneyAllocator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private MoneyAllocator() {
    }

    /** Equal split. The first (total % parts) participants get one extra cent. */
    public static List<BigDecimal> splitEvenly(BigDecimal total, int parts) {
        if (parts <= 0) {
            throw new IllegalArgumentException("parts must be positive");
        }
        long cents = toCents(total);
        long base = cents / parts;
        long remainder = cents % parts;

        List<BigDecimal> result = new ArrayList<>(parts);
        for (int i = 0; i < parts; i++) {
            result.add(fromCents(base + (i < remainder ? 1 : 0)));
        }
        return result;
    }

    /**
     * Percentage split (percentages must total exactly 100). Each share is floored to whole cents, then the
     * leftover cents go to the shares that lost the most to flooring (ties: lowest index first).
     */
    public static List<BigDecimal> allocateByPercent(BigDecimal total, List<BigDecimal> percents) {
        BigDecimal sum = percents.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(HUNDRED) != 0) {
            throw new IllegalArgumentException("percentages must sum to 100, got " + sum);
        }

        long cents = toCents(total);
        int n = percents.size();
        long[] shares = new long[n];
        BigDecimal[] fractions = new BigDecimal[n];
        long allocated = 0;

        for (int i = 0; i < n; i++) {
            // exact share in cents, e.g. 10000 cents * 33.33 / 100 = 3333.0000 (division by 100 always terminates)
            BigDecimal exact = BigDecimal.valueOf(cents).multiply(percents.get(i)).movePointLeft(2);
            BigDecimal floor = exact.setScale(0, RoundingMode.DOWN);
            shares[i] = floor.longValueExact();
            fractions[i] = exact.subtract(floor);
            allocated += shares[i];
        }

        long leftover = cents - allocated;   // always in [0, n-1]
        Integer[] order = IntStream.range(0, n).boxed().toArray(Integer[]::new);
        Arrays.sort(order, Comparator.comparing((Integer i) -> fractions[i]).reversed().thenComparingInt(i -> i));
        for (int k = 0; k < leftover; k++) {
            shares[order[k]]++;
        }

        List<BigDecimal> result = new ArrayList<>(n);
        for (long share : shares) {
            result.add(fromCents(share));
        }
        return result;
    }

    static long toCents(BigDecimal amount) {
        return amount.setScale(Money.SCALE, RoundingMode.UNNECESSARY).movePointRight(Money.SCALE).longValueExact();
    }

    static BigDecimal fromCents(long cents) {
        return BigDecimal.valueOf(cents, Money.SCALE);
    }
}
