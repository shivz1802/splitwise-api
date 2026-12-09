package com.splitwise.expense;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.splitwise.expense.ExpenseDtos.CreateExpenseRequest;
import com.splitwise.expense.ExpenseDtos.ExpenseResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/groups/{groupId}/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponse create(@AuthenticationPrincipal UUID userId, @PathVariable UUID groupId,
                                  @Valid @RequestBody CreateExpenseRequest request) {
        return expenseService.create(userId, groupId, request);
    }

    @GetMapping
    public Page<ExpenseResponse> list(@AuthenticationPrincipal UUID userId, @PathVariable UUID groupId,
                                      @PageableDefault(size = 20, sort = "expenseDate", direction = Sort.Direction.DESC)
                                      Pageable pageable) {
        return expenseService.list(userId, groupId, pageable);
    }

    @GetMapping("/{expenseId}")
    public ExpenseResponse get(@AuthenticationPrincipal UUID userId, @PathVariable UUID groupId,
                               @PathVariable UUID expenseId) {
        return expenseService.get(userId, groupId, expenseId);
    }

    @DeleteMapping("/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UUID userId, @PathVariable UUID groupId,
                       @PathVariable UUID expenseId) {
        expenseService.delete(userId, groupId, expenseId);
    }
}
