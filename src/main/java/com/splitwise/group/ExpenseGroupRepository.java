package com.splitwise.group;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface ExpenseGroupRepository extends JpaRepository<ExpenseGroup, UUID> {

    @Query("""
            select g from ExpenseGroup g
            where g.id in (select m.id.groupId from GroupMember m
                           where m.id.userId = :userId and m.leftAt is null)
            order by g.createdAt desc
            """)
    List<ExpenseGroup> findActiveGroupsForUser(UUID userId);

    /**
     * SELECT ... FOR UPDATE on the group row. Used to serialize check-then-act operations per group
     * (e.g. "is there still another owner?") that READ COMMITTED alone would let two transactions race through.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from ExpenseGroup g where g.id = :id")
    Optional<ExpenseGroup> findByIdForUpdate(UUID id);
}
