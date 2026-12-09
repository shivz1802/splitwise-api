package com.splitwise.expense;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.splitwise.common.ApiException;
import com.splitwise.common.Money;
import com.splitwise.expense.ExpenseDtos.ParticipantShare;

/**
 * Pure business logic: no Spring, no database. That is why it is trivially unit-testable.
 * Turns "who is involved and how" into the exact amount each person owes.
 */
public final class SplitCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public record ComputedSplit(UUID userId, BigDecimal amountOwed, BigDecimal percentage) {
    }

    private SplitCalculator() {
    }

    public static List<ComputedSplit> compute(SplitType type, BigDecimal total, List<ParticipantShare> participants) {
        if (participants == null || participants.isEmpty()) {
            throw ApiException.badRequest("At least one participant is required");
        }
        Set<UUID> seen = new HashSet<>();
        for (ParticipantShare p : participants) {
            if (!seen.add(p.userId())) {
                throw ApiException.badRequest("Duplicate participant: " + p.userId());
            }
        }

        // Deterministic order => deterministic "who gets the extra cent", independent of request order.
        List<ParticipantShare> sorted = participants.stream()
                .sorted(Comparator.comparing(ParticipantShare::userId))
                .toList();

        return switch (type) {
            case EQUAL -> equal(total, sorted);
            case EXACT -> exact(total, sorted);
            case PERCENT -> percent(total, sorted);
        };
    }

    private static List<ComputedSplit> equal(BigDecimal total, List<ParticipantShare> participants) {
        List<BigDecimal> amounts = MoneyAllocator.splitEvenly(total, participants.size());
        return zip(participants, amounts, null);
    }

    private static List<ComputedSplit> exact(BigDecimal total, List<ParticipantShare> participants) {
        List<BigDecimal> amounts = participants.stream().map(p -> {
            if (p.value() == null || p.value().signum() < 0) {
                throw ApiException.badRequest("Each participant needs a non-negative exact amount");
            }
            return Money.requireExactCents(p.value(), "split amount");
        }).toList();

        BigDecimal sum = amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        // compareTo, never equals: 50.0 and 50.00 are equal money but not equal BigDecimals.
        if (sum.compareTo(total) != 0) {
            throw ApiException.badRequest("Exact amounts must sum to the expense total (got " + sum + ", expected " + total + ")");
        }
        return zip(participants, amounts, null);
    }

    private static List<ComputedSplit> percent(BigDecimal total, List<ParticipantShare> participants) {
        List<BigDecimal> percents = participants.stream().map(p -> {
            if (p.value() == null || p.value().signum() < 0 || p.value().compareTo(HUNDRED) > 0) {
                throw ApiException.badRequest("Each percentage must be between 0 and 100");
            }
            return Money.requireExactCents(p.value(), "percentage");
        }).toList();

        BigDecimal sum = percents.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(HUNDRED) != 0) {
            throw ApiException.badRequest("Percentages must sum to 100 (got " + sum + ")");
        }
        List<BigDecimal> amounts = MoneyAllocator.allocateByPercent(total, percents);
        return zip(participants, amounts, percents);
    }

    private static List<ComputedSplit> zip(List<ParticipantShare> participants, List<BigDecimal> amounts,
                                           List<BigDecimal> percents) {
        return java.util.stream.IntStream.range(0, participants.size())
                .mapToObj(i -> new ComputedSplit(
                        participants.get(i).userId(),
                        amounts.get(i),
                        percents == null ? null : percents.get(i)))
                .toList();
    }
}
