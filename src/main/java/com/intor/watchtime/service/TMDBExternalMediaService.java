package com.intor.watchtime.service;

import com.intor.watchtime.config.TMDBClient;
import com.intor.watchtime.dto.response.media.*;
import com.intor.watchtime.dto.response.media.tmdb.TMDBMovieDetailsResponse;
import com.intor.watchtime.dto.response.media.tmdb.TMDBPage;
import com.intor.watchtime.dto.response.media.tmdb.TMDBResponse;
import com.intor.watchtime.dto.response.media.tmdb.TMDBSeriesDetailsResponse;
import com.intor.watchtime.entity.Provider;
import com.intor.watchtime.mapper.TMDBMediaMapper;
import com.intor.watchtime.util.CountryResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
class TMDBExternalMediaService implements ExternalMediaService {

    @Value("${media.provider}")
    private Provider provider;

    private final TMDBClient tmdbClient;
    private final TMDBMediaMapper tmdbMediaMapper;
    private final WatchStatsService watchStatsService;
    private final CountryResolver countryResolver;

    @Override
    public MediaPageResponse getTrendingAll(TimeWindow timeWindow, int page) {
        TMDBPage<TMDBResponse> tmdbPage = tmdbClient.getTrendingAll(toTmdb(timeWindow), page);
        return toPageResponse(tmdbPage);
    }

    private TMDBClient.TimeWindow toTmdb(TimeWindow timeWindow) {
        return switch (timeWindow) {
            case DAY -> TMDBClient.TimeWindow.day;
            case WEEK -> TMDBClient.TimeWindow.week;
        };
    }

    @Override
    public MovieDetailsResponse getMovieDetails(Long id) {
        TMDBMovieDetailsResponse response = tmdbClient.getMovieDetails(id, "credits,watch/providers,videos");
        MovieWatchInfo movieWatchInfo = watchStatsService.getMovieWatchStats(id, provider);
        return tmdbMediaMapper.toMovieDetailsResponse(response, movieWatchInfo, countryResolver.resolve());
    }

    @Override
    public SeriesDetailsResponse getSeriesDetails(Long id) {
        Map<Integer, SeasonWatchInfo> seasonsWatchInfo = watchStatsService.getSeasonsWatchStats(id, provider);
        SeriesWatchInfo seriesWatchInfo = watchStatsService.getSeriesWatchStats(id, provider);
        TMDBSeriesDetailsResponse response = tmdbClient.getSeriesDetails(id, "aggregate_credits,watch/providers,videos");
        return tmdbMediaMapper.toSeriesDetailsResponse(response, seriesWatchInfo, seasonsWatchInfo, countryResolver.resolve());
    }

    @Override
    public SeasonDetailsResponse getSeasonDetails(Long seriesId, Integer seasonNumber) {
        Map<Integer, EpisodeWatchInfo> episodesWatchInfo = watchStatsService.getEpisodesWatchInfoInSeason(seriesId, provider, seasonNumber);
        return tmdbMediaMapper.toSeasonDetailsResponse(tmdbClient.getSeasonDetails(seriesId, seasonNumber), episodesWatchInfo);
    }

    @Override
    public MediaPageResponse search(String query, int page) {
        TMDBPage<TMDBResponse> tmdbPage = tmdbClient.searchAll(query, page);
        return toPageResponse(tmdbPage);
    }

    private MediaPageResponse toPageResponse(TMDBPage<TMDBResponse> tmdbPage) {
        return tmdbMediaMapper.toMediaPageResponse(
                tmdbPage,
                getWatchedIds(tmdbPage, TMDBResponse.TMDBMovieResponse.class, true),
                getWatchedIds(tmdbPage, TMDBResponse.TMDBSeriesResponse.class, false)
        );
    }

    private Set<Long> getWatchedIds(TMDBPage<TMDBResponse> tmdbPage, Class<? extends TMDBResponse> type, boolean isMovie) {
        Set<Long> ids = tmdbPage.results().stream()
                .filter(type::isInstance)
                .map(TMDBResponse::getId)
                .collect(Collectors.toSet());
        return watchStatsService.getWatchedExternalIds(ids, provider, isMovie);
    }
}
