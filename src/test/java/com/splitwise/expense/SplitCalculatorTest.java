package com.splitwise.expense;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.splitwise.common.ApiException;
import com.splitwise.expense.ExpenseDtos.ParticipantShare;
import com.splitwise.expense.SplitCalculator.ComputedSplit;

class SplitCalculatorTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    @Test
    void equalSplitIsIndependentOfRequestOrder() {
        BigDecimal total = bd("100.00");
        var forward = SplitCalculator.compute(SplitType.EQUAL, total,
                List.of(new ParticipantShare(A, null), new ParticipantShare(B, null), new ParticipantShare(C, null)));
        var reversed = SplitCalculator.compute(SplitType.EQUAL, total,
                List.of(new ParticipantShare(C, null), new ParticipantShare(B, null), new ParticipantShare(A, null)));
        assertEquals(forward, reversed);
        assertEquals(bd("33.34"), forward.get(0).amountOwed());
    }

    @Test
    void exactSplitMustSumToTotal() {
        var ok = SplitCalculator.compute(SplitType.EXACT, bd("30.00"),
                List.of(new ParticipantShare(A, bd("10.50")), new ParticipantShare(B, bd("19.50"))));
        assertEquals(2, ok.size());

        assertThrows(ApiException.class, () -> SplitCalculator.compute(SplitType.EXACT, bd("30.00"),
                List.of(new ParticipantShare(A, bd("10.00")), new ParticipantShare(B, bd("19.00")))));
    }

    @Test
    void exactSplitAcceptsDifferentScalesOfTheSameAmount() {
        // 30 and 30.00 are the same money; equals() would wrongly reject this, compareTo() must not.
        var result = SplitCalculator.compute(SplitType.EXACT, bd("30.00"),
                List.of(new ParticipantShare(A, bd("30"))));
        assertEquals(bd("30.00"), result.get(0).amountOwed());
    }

    @Test
    void percentSplitMustTotalHundredAndKeepsPercentage() {
        List<ComputedSplit> result = SplitCalculator.compute(SplitType.PERCENT, bd("200.00"),
                List.of(new ParticipantShare(A, bd("25")), new ParticipantShare(B, bd("75"))));
        assertEquals(bd("50.00"), result.get(0).amountOwed());
        assertEquals(bd("150.00"), result.get(1).amountOwed());
        assertEquals(bd("25.00"), result.get(0).percentage());

        assertThrows(ApiException.class, () -> SplitCalculator.compute(SplitType.PERCENT, bd("200.00"),
                List.of(new ParticipantShare(A, bd("25")), new ParticipantShare(B, bd("70")))));
    }

    @Test
    void rejectsDuplicatesEmptyAndNegativeAmounts() {
        assertThrows(ApiException.class, () -> SplitCalculator.compute(SplitType.EQUAL, bd("10.00"),
                List.of(new ParticipantShare(A, null), new ParticipantShare(A, null))));
        assertThrows(ApiException.class, () -> SplitCalculator.compute(SplitType.EQUAL, bd("10.00"), List.of()));
        assertThrows(ApiException.class, () -> SplitCalculator.compute(SplitType.EXACT, bd("10.00"),
                List.of(new ParticipantShare(A, bd("-5.00")), new ParticipantShare(B, bd("15.00")))));
    }

    @Test
    void rejectsSubCentPrecisionInsteadOfSilentlyRounding() {
        assertThrows(ApiException.class, () -> SplitCalculator.compute(SplitType.EXACT, bd("10.00"),
                List.of(new ParticipantShare(A, bd("10.005")))));
    }
}
