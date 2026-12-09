package com.splitwise.group;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GroupMemberRepository extends JpaRepository<GroupMember, GroupMemberId> {

    @Query("select m from GroupMember m where m.id.groupId = :groupId and m.leftAt is null")
    List<GroupMember> findActiveByGroupId(java.util.UUID groupId);

    @Query("""
            select count(m) from GroupMember m
            where m.id.groupId = :groupId and m.role = :role and m.leftAt is null
            """)
    long countActiveByGroupIdAndRole(java.util.UUID groupId, GroupRole role);
}
