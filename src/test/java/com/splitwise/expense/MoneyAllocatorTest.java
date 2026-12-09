package com.splitwise.expense;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class MoneyAllocatorTest {

    private static BigDecimal sum(List<BigDecimal> parts) {
        return parts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ---- the floating-point lesson, as executable documentation ----

    @Test
    void doublesCannotRepresentMoneyButBigDecimalCan() {
        assertNotEquals(0.3, 0.1 + 0.2);
        assertEquals(0, new BigDecimal("0.1").add(new BigDecimal("0.2")).compareTo(new BigDecimal("0.3")));
    }

    @Test
    void bigDecimalEqualsIsScaleSensitiveSoAlwaysUseCompareTo() {
        BigDecimal a = new BigDecimal("2.0");
        BigDecimal b = new BigDecimal("2.00");
        assertNotEquals(a, b);
        assertEquals(0, a.compareTo(b));
    }

    // ---- equal split ----

    @Test
    void hundredSplitThreeWaysGivesExtraCentToFirst() {
        List<BigDecimal> parts = MoneyAllocator.splitEvenly(new BigDecimal("100.00"), 3);
        assertEquals(List.of(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33")), parts);
    }

    @Test
    void oneCentSplitThreeWays() {
        List<BigDecimal> parts = MoneyAllocator.splitEvenly(new BigDecimal("0.01"), 3);
        assertEquals(List.of(new BigDecimal("0.01"), new BigDecimal("0.00"), new BigDecimal("0.00")), parts);
    }

    @Test
    void evenSplitAlwaysSumsToTotal() {
        Random random = new Random(42);
        for (int i = 0; i < 5_000; i++) {
            BigDecimal total = BigDecimal.valueOf(1 + random.nextInt(10_000_000), 2);
            int parts = 1 + random.nextInt(50);
            List<BigDecimal> result = MoneyAllocator.splitEvenly(total, parts);
            assertEquals(0, sum(result).compareTo(total), "total=" + total + " parts=" + parts);
            BigDecimal min = result.stream().min(BigDecimal::compareTo).orElseThrow();
            BigDecimal max = result.stream().max(BigDecimal::compareTo).orElseThrow();
            assertTrue(max.subtract(min).compareTo(new BigDecimal("0.01")) <= 0, "shares differ by more than a cent");
        }
    }

    // ---- percentage split ----

    @Test
    void percentSplitWithCleanNumbers() {
        List<BigDecimal> parts = MoneyAllocator.allocateByPercent(new BigDecimal("100.00"),
                List.of(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34")));
        assertEquals(List.of(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.34")), parts);
    }

    @Test
    void percentSplitDistributesLeftoverCent() {
        List<BigDecimal> parts = MoneyAllocator.allocateByPercent(new BigDecimal("0.01"),
                List.of(new BigDecimal("50.00"), new BigDecimal("50.00")));
        assertEquals(0, sum(parts).compareTo(new BigDecimal("0.01")));
    }

    @Test
    void percentSplitRejectsPercentagesNotTotallingHundred() {
        assertThrows(IllegalArgumentException.class, () -> MoneyAllocator.allocateByPercent(
                new BigDecimal("10.00"), List.of(new BigDecimal("33.33"), new BigDecimal("33.33"), new BigDecimal("33.33"))));
    }

    @Test
    void percentSplitAlwaysSumsToTotalAndStaysWithinOneCentOfExact() {
        Random random = new Random(7);
        for (int i = 0; i < 5_000; i++) {
            BigDecimal total = BigDecimal.valueOf(1 + random.nextInt(10_000_000), 2);
            int n = 1 + random.nextInt(8);

            // n-1 random cut points in basis points (0.01%) => n shares summing to exactly 10000 bp = 100.00%
            int[] cuts = new int[n + 1];
            cuts[n] = 10_000;
            for (int c = 1; c < n; c++) {
                cuts[c] = random.nextInt(10_001);
            }
            Arrays.sort(cuts);
            List<BigDecimal> percents = new ArrayList<>();
            for (int c = 0; c < n; c++) {
                percents.add(BigDecimal.valueOf(cuts[c + 1] - cuts[c], 2));
            }

            List<BigDecimal> result = MoneyAllocator.allocateByPercent(total, percents);

            assertEquals(0, sum(result).compareTo(total), "total=" + total + " percents=" + percents);
            for (int c = 0; c < n; c++) {
                BigDecimal exact = total.multiply(percents.get(c)).divide(BigDecimal.valueOf(100));
                BigDecimal diff = result.get(c).subtract(exact).abs();
                assertTrue(diff.compareTo(new BigDecimal("0.01")) < 0, "share " + c + " off by " + diff);
            }
        }
    }
}
