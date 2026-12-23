package com.intor.watchtime.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.util.List;

@Builder
public record AdminStatsResponse(
        long users,
        long newUsers,
        long activeUsers,
        long watchedMovies,
        long watchedEpisodes,
        long totalMinutesWatched,
        List<DailyWatchesResponse> dailyWatches,
        List<TopTitleResponse> topTitles

) {

    public record DailyWatchesResponse(
            LocalDate date,
            long movies,
            long episodes
    ) {
    }

    public record TopTitleResponse(
            String title,
            boolean isMovie,
            long watches
    ) {
    }
}
