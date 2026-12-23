package com.intor.watchtime.dto.response;

import com.intor.watchtime.entity.Role;
import com.intor.watchtime.entity.SignInMethod;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminUserPageResponse(
        List<AdminUserResponse> items,
        int page,
        int size,
        long total,
        FilterCounts counts
) {

    public record AdminUserResponse(
            UUID id,
            String displayName,
            String email,
            String pictureUrl,
            Role role,
            boolean blocked,
            SignInMethod signInMethod,
            Instant createdAt,
            Instant lastWatchedAt,
            long watches,
            long minutesWatched
    ) {
    }

    public record FilterCounts(
            long all,
            long admins,
            long blocked
    ) {
    }
}
