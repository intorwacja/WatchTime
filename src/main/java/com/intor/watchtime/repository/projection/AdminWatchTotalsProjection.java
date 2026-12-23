package com.intor.watchtime.repository.projection;

public record AdminWatchTotalsProjection(
        long activeUsers,
        long movies,
        long episodes,
        long minutesWatched
) {
}
