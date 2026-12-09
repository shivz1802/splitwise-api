package com.splitwise.group;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class GroupDtos {

    private GroupDtos() {
    }

    public record CreateGroupRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "must be a 3-letter ISO currency code") String currency) {
    }

    public record AddMemberRequest(@NotBlank @Email String email) {
    }

    public record MemberResponse(UUID userId, String displayName, GroupRole role) {
    }

    public record GroupResponse(UUID id, String name, String currency, List<MemberResponse> members) {
    }
}
