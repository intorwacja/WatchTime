package com.intor.watchtime.repository.projection;

public record TopTitleProjection(
        String title,
        boolean isMovie,
        long viewers
) {
}
