package com.intor.watchtime.dto.response.media;

import lombok.Builder;

import java.util.List;

@Builder
public record WatchProviders(
        String country,
        String link,
        List<WatchProvider> flatrate,
        List<WatchProvider> free,
        List<WatchProvider> ads,
        List<WatchProvider> rent,
        List<WatchProvider> buy
) {
    public WatchProviders {
        flatrate = flatrate != null ? flatrate : List.of();
        free = free != null ? free : List.of();
        ads = ads != null ? ads : List.of();
        rent = rent != null ? rent : List.of();
        buy = buy != null ? buy : List.of();
    }

    public record WatchProvider(
            long id,
            String name,
            String logoPath
    ) {}
}
