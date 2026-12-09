package com.splitwise.group;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** Membership is a row with a lifecycle (joined_at / left_at), never a delete. */
@Entity
@Table(name = "group_members")
public class GroupMember {

    @EmbeddedId
    private GroupMemberId id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GroupRole role;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    protected GroupMember() {
        // for JPA
    }

    public GroupMember(UUID groupId, UUID userId, GroupRole role) {
        this.id = new GroupMemberId(groupId, userId);
        this.role = role;
        this.joinedAt = Instant.now();
    }

    public GroupMemberId getId() {
        return id;
    }

    public UUID getUserId() {
        return id.getUserId();
    }

    public GroupRole getRole() {
        return role;
    }

    public boolean isActive() {
        return leftAt == null;
    }

    public void leave() {
        this.leftAt = Instant.now();
    }

    /** Re-joining resets the lifecycle and always comes back as a plain member. */
    public void rejoin() {
        this.leftAt = null;
        this.joinedAt = Instant.now();
        this.role = GroupRole.MEMBER;
    }
}
