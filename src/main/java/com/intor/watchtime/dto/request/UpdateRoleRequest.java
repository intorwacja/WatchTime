package com.intor.watchtime.dto.request;

import com.intor.watchtime.entity.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateRoleRequest(
        @NotNull Role role
) {
}
