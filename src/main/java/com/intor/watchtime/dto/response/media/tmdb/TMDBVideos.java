package com.intor.watchtime.dto.response.media.tmdb;

import java.util.List;

public record TMDBVideos(List<TMDBVideo> results) {
    public record TMDBVideo(
            String key,
            String site,
            String type,
            boolean official
    ) {}
}
