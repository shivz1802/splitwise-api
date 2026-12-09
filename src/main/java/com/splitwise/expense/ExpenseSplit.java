package com.splitwise.expense;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "expense_splits")
public class ExpenseSplit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expense_id", nullable = false, updatable = false)
    private Expense expense;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "amount_owed", nullable = false, precision = 19, scale = 2)
    private BigDecimal amountOwed;

    @Column(precision = 5, scale = 2)
    private BigDecimal percentage;

    protected ExpenseSplit() {
        // for JPA
    }

    ExpenseSplit(UUID userId, BigDecimal amountOwed, BigDecimal percentage) {
        this.userId = userId;
        this.amountOwed = amountOwed;
        this.percentage = percentage;
    }

    void setExpense(Expense expense) {
        this.expense = expense;
    }

    public UUID getUserId() {
        return userId;
    }

    public BigDecimal getAmountOwed() {
        return amountOwed;
    }

    public BigDecimal getPercentage() {
        return percentage;
    }
}
