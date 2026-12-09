package com.splitwise.expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ExpenseDtos {

    private ExpenseDtos() {
    }

    /** `value` is ignored for EQUAL, an exact amount for EXACT, a percentage for PERCENT. */
    public record ParticipantShare(
            @NotNull UUID userId,
            @Digits(integer = 17, fraction = 2, message = "at most 2 decimal places") BigDecimal value) {
    }

    public record CreateExpenseRequest(
            @NotBlank @Size(max = 255) String description,
            @NotNull @DecimalMin(value = "0.01", message = "must be at least 0.01")
            @Digits(integer = 17, fraction = 2, message = "at most 2 decimal places") BigDecimal amount,
            @NotNull UUID paidBy,
            @NotNull SplitType splitType,
            LocalDate expenseDate,
            @NotEmpty @Size(max = 100) List<@Valid ParticipantShare> participants) {
    }

    public record SplitResponse(UUID userId, BigDecimal amountOwed, BigDecimal percentage) {
    }

    public record ExpenseResponse(
            UUID id, UUID groupId, UUID paidBy, String description, BigDecimal amount, String currency,
            SplitType splitType, LocalDate expenseDate, Instant createdAt, List<SplitResponse> splits) {

        static ExpenseResponse from(Expense e) {
            return new ExpenseResponse(
                    e.getId(), e.getGroupId(), e.getPaidBy(), e.getDescription(), e.getAmount(), e.getCurrency(),
                    e.getSplitType(), e.getExpenseDate(), e.getCreatedAt(),
                    e.getSplits().stream()
                            .map(s -> new SplitResponse(s.getUserId(), s.getAmountOwed(), s.getPercentage()))
                            .toList());
        }
    }
}
