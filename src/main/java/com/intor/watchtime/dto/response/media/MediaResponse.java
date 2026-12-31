package com.intor.watchtime.dto.response.media;

import lombok.Builder;

@Builder
public record MediaResponse(
        Long id,
        String title,
        double voteAverage,
        String posterPath,
        String backdropPath,
        String mediaType,
        String releaseDate,
        boolean watched
) {}
