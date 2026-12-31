package com.intor.watchtime.dto.response.media;

import lombok.Builder;

@Builder
public record CastMember(
        String name,
        String knownForDepartment,
        String profilePath,
        String character
) {}
