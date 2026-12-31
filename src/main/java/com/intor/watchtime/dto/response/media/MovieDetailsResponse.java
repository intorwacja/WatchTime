package com.intor.watchtime.dto.response.media;

import lombok.Builder;

import java.util.List;

@Builder
public record MovieDetailsResponse(
        String title,
        String overview,
        double voteAverage,
        Integer runtime,
        int voteCount,
        String releaseDate,
        String posterPath,
        String backdropPath,
        List<CastMember> cast,
        MovieWatchInfo movieWatchInfo,
        WatchProviders watchProviders,
        String trailerKey
) {
}
