package com.intor.watchtime.repository.projection;

public record UserFilterCountsProjection(
        long all,
        long admins,
        long blocked
) {
}
