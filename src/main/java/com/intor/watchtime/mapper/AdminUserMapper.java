package com.intor.watchtime.mapper;

import com.intor.watchtime.dto.response.AdminUserPageResponse;
import com.intor.watchtime.entity.AdminUserStats;
import com.intor.watchtime.repository.projection.UserFilterCountsProjection;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class AdminUserMapper {

    public AdminUserPageResponse toPageResponse(Page<AdminUserStats> users,
                                                UserFilterCountsProjection counts) {
        return new AdminUserPageResponse(
                users.getContent().stream().map(this::toResponse).toList(),
                users.getNumber(),
                users.getSize(),
                users.getTotalElements(),
                new AdminUserPageResponse.FilterCounts(counts.all(), counts.admins(), counts.blocked())
        );
    }

    private AdminUserPageResponse.AdminUserResponse toResponse(AdminUserStats user) {
        return new AdminUserPageResponse.AdminUserResponse(
                user.getId(),
                user.getDisplayName(),
                user.getEmail(),
                user.getPictureUrl(),
                user.getRole(),
                user.isBlocked(),
                signInMethod(user.getSubject()),
                user.getCreatedAt(),
                user.getLastWatchedAt(),
                user.getWatches(),
                user.getMinutesWatched()
        );
    }

    private String signInMethod(String subject) {
        String provider = subject.split("\\|", 2)[0];

        return switch (provider) {
            case "google-oauth2" -> "GOOGLE";
            case "apple" -> "APPLE";
            case "auth0" -> "PASSWORD";
            default -> "OTHER";
        };
    }
}