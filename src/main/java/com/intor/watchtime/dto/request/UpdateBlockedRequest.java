package com.intor.watchtime.dto.request;

import jakarta.validation.constraints.NotNull;

public record UpdateBlockedRequest(
        @NotNull Boolean blocked
) {
}