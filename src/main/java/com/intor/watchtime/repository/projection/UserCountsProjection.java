package com.intor.watchtime.repository.projection;

public record UserCountsProjection(
        long users,
        long newUsers
) {
}
