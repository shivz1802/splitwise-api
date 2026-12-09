package com.splitwise.expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwise.common.ApiException;
import com.splitwise.common.Money;
import com.splitwise.expense.ExpenseDtos.CreateExpenseRequest;
import com.splitwise.expense.ExpenseDtos.ExpenseResponse;
import com.splitwise.expense.SplitCalculator.ComputedSplit;
import com.splitwise.group.ExpenseGroup;
import com.splitwise.group.GroupService;

@Service
public class ExpenseService {

    private final ExpenseRepository expenses;
    private final GroupService groupService;

    public ExpenseService(ExpenseRepository expenses, GroupService groupService) {
        this.expenses = expenses;
        this.groupService = groupService;
    }

    @Transactional
    public ExpenseResponse create(UUID actorId, UUID groupId, CreateExpenseRequest req) {
        ExpenseGroup group = groupService.getGroupForMember(groupId, actorId);

        BigDecimal amount = Money.requireExactCents(req.amount(), "amount");

        Set<UUID> activeMembers = groupService.activeMemberIds(groupId);
        if (!activeMembers.contains(req.paidBy())) {
            throw ApiException.badRequest("Payer must be an active member of the group");
        }
        for (var p : req.participants()) {
            if (!activeMembers.contains(p.userId())) {
                throw ApiException.badRequest("Participant is not an active member of the group: " + p.userId());
            }
        }

        List<ComputedSplit> computed = SplitCalculator.compute(req.splitType(), amount, req.participants());

        // Defence in depth: the whole point of this system is that this can never be false.
        BigDecimal splitTotal = computed.stream().map(ComputedSplit::amountOwed).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (splitTotal.compareTo(amount) != 0) {
            throw new IllegalStateException("Split total " + splitTotal + " != expense amount " + amount);
        }

        Expense expense = new Expense(groupId, req.paidBy(), req.description().trim(), amount,
                group.getCurrency(), req.splitType(),
                req.expenseDate() != null ? req.expenseDate() : LocalDate.now(), actorId);
        computed.forEach(c -> expense.addSplit(new ExpenseSplit(c.userId(), c.amountOwed(), c.percentage())));

        // TODO(ledger milestone): write ledger entries here, in this same transaction.
        // TODO(events milestone): publish ExpenseCreated after commit.
        return ExpenseResponse.from(expenses.save(expense));
    }

    @Transactional(readOnly = true)
    public Page<ExpenseResponse> list(UUID actorId, UUID groupId, Pageable pageable) {
        groupService.getGroupForMember(groupId, actorId);
        // Map to DTOs INSIDE the transaction: splits are lazy and open-in-view is off.
        return expenses.findByGroupIdAndDeletedAtIsNull(groupId, pageable).map(ExpenseResponse::from);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse get(UUID actorId, UUID groupId, UUID expenseId) {
        groupService.getGroupForMember(groupId, actorId);
        return ExpenseResponse.from(find(groupId, expenseId));
    }

    @Transactional
    public void delete(UUID actorId, UUID groupId, UUID expenseId) {
        groupService.getGroupForMember(groupId, actorId);
        Expense expense = find(groupId, expenseId);
        if (!expense.getCreatedBy().equals(actorId) && !groupService.isOwner(groupId, actorId)) {
            throw ApiException.forbidden("Only the creator or a group owner can delete an expense");
        }
        // Soft delete: history is preserved. TODO(ledger milestone): append reversing ledger entries.
        expense.markDeleted();
    }

    private Expense find(UUID groupId, UUID expenseId) {
        return expenses.findByIdAndGroupIdAndDeletedAtIsNull(expenseId, groupId)
                .orElseThrow(() -> ApiException.notFound("Expense not found"));
    }
}
