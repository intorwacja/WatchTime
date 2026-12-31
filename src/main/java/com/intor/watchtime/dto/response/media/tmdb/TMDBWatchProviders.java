package com.intor.watchtime.dto.response.media.tmdb;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

public record TMDBWatchProviders(Map<String, CountryOffers> results) {

    public record CountryOffers(
            String link,
            List<TMDBProvider> flatrate,
            List<TMDBProvider> free,
            List<TMDBProvider> ads,
            List<TMDBProvider> rent,
            List<TMDBProvider> buy
    ) {}

    public record TMDBProvider(
            @JsonProperty("provider_id") long providerId,
            @JsonProperty("provider_name") String providerName,
            @JsonProperty("logo_path") String logoPath,
            @JsonProperty("display_priority") int displayPriority
    ) {}
}
