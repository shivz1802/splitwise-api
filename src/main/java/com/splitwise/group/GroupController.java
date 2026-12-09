package com.splitwise.group;

import java.util.List;
import java.util.UUID;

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

import com.splitwise.group.GroupDtos.AddMemberRequest;
import com.splitwise.group.GroupDtos.CreateGroupRequest;
import com.splitwise.group.GroupDtos.GroupResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse create(@AuthenticationPrincipal UUID userId, @Valid @RequestBody CreateGroupRequest request) {
        return groupService.create(userId, request);
    }

    @GetMapping
    public List<GroupResponse> list(@AuthenticationPrincipal UUID userId) {
        return groupService.listForUser(userId);
    }

    @GetMapping("/{groupId}")
    public GroupResponse get(@AuthenticationPrincipal UUID userId, @PathVariable UUID groupId) {
        return groupService.get(groupId, userId);
    }

    @PostMapping("/{groupId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public GroupResponse addMember(@AuthenticationPrincipal UUID userId, @PathVariable UUID groupId,
                                   @Valid @RequestBody AddMemberRequest request) {
        return groupService.addMember(userId, groupId, request.email());
    }

    @DeleteMapping("/{groupId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal UUID userId, @PathVariable UUID groupId,
                             @PathVariable UUID memberId) {
        groupService.removeMember(userId, groupId, memberId);
    }
}
