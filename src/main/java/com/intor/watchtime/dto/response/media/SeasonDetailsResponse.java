package com.intor.watchtime.dto.response.media;

import lombok.Builder;

import java.util.List;

@Builder
public record SeasonDetailsResponse (
        Long externalId,
        String overview,
        List<SeasonEpisode> episodes
) {
    @Builder
    public record SeasonEpisode(
            Long externalId,
            String title,
            String overview,
            String releaseDate,
            int episodeNumber,
            int seasonNumber,
            String stillPath,
            Integer runtime,
            double voteAverage,
            EpisodeWatchInfo watchInfo
    ){}
}
