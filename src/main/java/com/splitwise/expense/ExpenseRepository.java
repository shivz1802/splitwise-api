package com.splitwise.expense;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExpenseRepository extends JpaRepository<Expense, UUID> {

    Page<Expense> findByGroupIdAndDeletedAtIsNull(UUID groupId, Pageable pageable);

    Optional<Expense> findByIdAndGroupIdAndDeletedAtIsNull(UUID id, UUID groupId);
}
