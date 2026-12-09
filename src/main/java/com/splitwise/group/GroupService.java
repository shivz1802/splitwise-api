package com.splitwise.group;

import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.splitwise.common.ApiException;
import com.splitwise.group.GroupDtos.CreateGroupRequest;
import com.splitwise.group.GroupDtos.GroupResponse;
import com.splitwise.group.GroupDtos.MemberResponse;
import com.splitwise.user.User;
import com.splitwise.user.UserRepository;

@Service
public class GroupService {

    private final ExpenseGroupRepository groups;
    private final GroupMemberRepository members;
    private final UserRepository users;

    public GroupService(ExpenseGroupRepository groups, GroupMemberRepository members, UserRepository users) {
        this.groups = groups;
        this.members = members;
        this.users = users;
    }

    @Transactional
    public GroupResponse create(UUID userId, CreateGroupRequest req) {
        String currency = validateCurrency(req.currency());
        ExpenseGroup group = groups.save(new ExpenseGroup(req.name().trim(), currency, userId));
        members.save(new GroupMember(group.getId(), userId, GroupRole.OWNER));
        return toResponse(group);
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> listForUser(UUID userId) {
        return groups.findActiveGroupsForUser(userId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public GroupResponse get(UUID groupId, UUID userId) {
        return toResponse(getGroupForMember(groupId, userId));
    }

    @Transactional
    public GroupResponse addMember(UUID actorId, UUID groupId, String email) {
        ExpenseGroup group = getGroupForMember(groupId, actorId);
        requireOwner(groupId, actorId);

        User user = users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> ApiException.notFound("No user registered with that email"));

        GroupMemberId id = new GroupMemberId(groupId, user.getId());
        var existing = members.findById(id);
        if (existing.isPresent()) {
            if (existing.get().isActive()) {
                throw ApiException.conflict("User is already a member of this group");
            }
            existing.get().rejoin();   // managed entity: dirty checking flushes the UPDATE at commit
        } else {
            members.save(new GroupMember(groupId, user.getId(), GroupRole.MEMBER));
        }
        return toResponse(group);
    }

    @Transactional
    public void removeMember(UUID actorId, UUID groupId, UUID targetUserId) {
        // Lock the group row: two owners leaving at the same instant must not both pass the
        // "is there another owner?" check below. This is a check-then-act race, solved with a row lock.
        groups.findByIdForUpdate(groupId).orElseThrow(() -> ApiException.notFound("Group not found"));
        requireActiveMember(groupId, actorId);

        boolean leavingSelf = actorId.equals(targetUserId);
        if (!leavingSelf) {
            requireOwner(groupId, actorId);
        }

        GroupMember target = members.findById(new GroupMemberId(groupId, targetUserId))
                .filter(GroupMember::isActive)
                .orElseThrow(() -> ApiException.notFound("User is not a member of this group"));

        if (target.getRole() == GroupRole.OWNER
                && members.countActiveByGroupIdAndRole(groupId, GroupRole.OWNER) <= 1) {
            throw ApiException.conflict("A group must keep at least one owner");
        }

        // TODO(settlement milestone): reject removal while the member's ledger balance is non-zero.
        target.leave();
    }

    // ---- helpers shared with other services (ExpenseService, later SettlementService) ----

    /** Loads the group only if the user is an active member. 404 (not 403) so non-members can't probe for ids. */
    @Transactional(readOnly = true)
    public ExpenseGroup getGroupForMember(UUID groupId, UUID userId) {
        ExpenseGroup group = groups.findById(groupId)
                .orElseThrow(() -> ApiException.notFound("Group not found"));
        if (!isActiveMember(groupId, userId)) {
            throw ApiException.notFound("Group not found");
        }
        return group;
    }

    @Transactional(readOnly = true)
    public Set<UUID> activeMemberIds(UUID groupId) {
        return members.findActiveByGroupId(groupId).stream()
                .map(GroupMember::getUserId)
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public boolean isOwner(UUID groupId, UUID userId) {
        return members.findById(new GroupMemberId(groupId, userId))
                .filter(GroupMember::isActive)
                .map(m -> m.getRole() == GroupRole.OWNER)
                .orElse(false);
    }

    private boolean isActiveMember(UUID groupId, UUID userId) {
        return members.findById(new GroupMemberId(groupId, userId)).filter(GroupMember::isActive).isPresent();
    }

    private void requireActiveMember(UUID groupId, UUID userId) {
        if (!isActiveMember(groupId, userId)) {
            throw ApiException.notFound("Group not found");
        }
    }

    private void requireOwner(UUID groupId, UUID userId) {
        if (!isOwner(groupId, userId)) {
            throw ApiException.forbidden("Only a group owner can do this");
        }
    }

    private static String validateCurrency(String code) {
        try {
            Currency currency = Currency.getInstance(code.toUpperCase(Locale.ROOT));
            if (currency.getDefaultFractionDigits() != 2) {
                throw ApiException.badRequest("Only currencies with 2 decimal places are supported");
            }
            return currency.getCurrencyCode();
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown currency code: " + code);
        }
    }

    private GroupResponse toResponse(ExpenseGroup group) {
        List<GroupMember> active = members.findActiveByGroupId(group.getId());
        Map<UUID, User> usersById = users.findAllById(active.stream().map(GroupMember::getUserId).toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        List<MemberResponse> memberResponses = active.stream()
                .map(m -> new MemberResponse(m.getUserId(), usersById.get(m.getUserId()).getDisplayName(), m.getRole()))
                .toList();
        return new GroupResponse(group.getId(), group.getName(), group.getCurrency(), memberResponses);
    }
}
