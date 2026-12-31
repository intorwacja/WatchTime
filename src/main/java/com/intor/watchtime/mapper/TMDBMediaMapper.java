package com.intor.watchtime.mapper;

import com.intor.watchtime.dto.response.media.*;
import com.intor.watchtime.dto.response.media.tmdb.*;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class TMDBMediaMapper {

    public MediaPageResponse toMediaPageResponse(TMDBPage<TMDBResponse> page, Set<Long> watchedMovieIds, Set<Long> watchedSeriesIds) {
        return new MediaPageResponse(
                page.page(),
                page.results().stream()
                        .filter(Objects::nonNull)
                        .map(r -> toMediaResponse(r, r instanceof TMDBResponse.TMDBMovieResponse ? watchedMovieIds : watchedSeriesIds))
                        .toList(),
                page.totalPages(),
                page.totalResults()
        );
    }

    public MediaResponse toMediaResponse(TMDBResponse tmdb, Set<Long> watchedMediaIds) {
        return switch (tmdb) {
            case TMDBResponse.TMDBMovieResponse m -> MediaResponse.builder()
                    .id(m.getId())
                    .title(m.getTitle())
                    .voteAverage(m.getVoteAverage())
                    .posterPath(m.getPosterPath())
                    .backdropPath(m.getBackdropPath())
                    .mediaType(m.getMediaType())
                    .releaseDate(m.getReleaseDate())
                    .watched(watchedMediaIds.contains(m.getId()))
                    .build();
            case TMDBResponse.TMDBSeriesResponse s -> MediaResponse.builder()
                    .id(s.getId())
                    .title(s.getName())
                    .voteAverage(s.getVoteAverage())
                    .posterPath(s.getPosterPath())
                    .backdropPath(s.getBackdropPath())
                    .mediaType(s.getMediaType())
                    .releaseDate(s.getFirstAirDate())
                    .watched(watchedMediaIds.contains(s.getId()))
                    .build();
            default -> throw new IllegalStateException("Unknown TMDB type: " + tmdb.getClass());
        };
    }

    public MovieDetailsResponse toMovieDetailsResponse(TMDBMovieDetailsResponse details, MovieWatchInfo movieWatchInfo, String country) {
        List<TMDBCredits.TMDBCastMember> cast = details.credits() != null ? details.credits().cast() : List.of();
        return MovieDetailsResponse.builder()
                .title(details.title())
                .overview(details.overview())
                .voteAverage(details.voteAverage())
                .runtime(details.runtime())
                .voteCount(details.voteCount())
                .releaseDate(details.releaseDate())
                .posterPath(details.posterPath())
                .backdropPath(details.backdropPath())
                .cast(cast.stream().map(this::toCastMember).toList())
                .movieWatchInfo(movieWatchInfo)
                .watchProviders(toWatchProviders(details.watchProviders(), country))
                .trailerKey(findTrailerKey(details.videos()))
                .build();
    }

    public SeriesDetailsResponse toSeriesDetailsResponse(TMDBSeriesDetailsResponse details, SeriesWatchInfo seriesWatchInfo, Map<Integer, SeasonWatchInfo> seasonsWatchInfo, String country) {
        List<TMDBAggregateCredits.TMDBAggregateCastMember> cast = details.aggregateCredits() != null
                ? details.aggregateCredits().cast() : List.of();
        List<TMDBSeason> seasons = details.seasons() != null ? details.seasons() : List.of();
        return SeriesDetailsResponse.builder()
                .title(details.name())
                .overview(details.overview())
                .voteAverage(details.voteAverage())
                .voteCount(details.voteCount())
                .releaseDate(details.firstAirDate())
                .posterPath(details.posterPath())
                .backdropPath(details.backdropPath())
                .numberOfSeasons(details.numberOfSeasons())
                .numberOfEpisodes(details.numberOfEpisodes())
                .watchInfo(seriesWatchInfo)
                .cast(cast.stream().map(this::toCastMember).toList())
                .seasons(seasons.stream()
                        .map(s -> toSeason(s, seasonsWatchInfo.get(s.seasonNumber())))
                        .toList())
                .watchProviders(toWatchProviders(details.watchProviders(), country))
                .trailerKey(findTrailerKey(details.videos()))
                .build();
    }

    public SeasonDetailsResponse toSeasonDetailsResponse(TMDBSeasonDetails seasonDetails, Map<Integer, EpisodeWatchInfo> episodesWatchInfo) {
        List<TMDBSeasonDetails.TMDBEpisode> episodes = seasonDetails.episodes() != null
                ? seasonDetails.episodes() : List.of();
        return SeasonDetailsResponse.builder()
                .externalId(seasonDetails.id())
                .overview(seasonDetails.overview())
                .episodes(episodes.stream()
                        .map(e -> toSeasonEpisode(e, episodesWatchInfo.get(e.episodeNumber())))
                        .toList())
                .build();
    }

    private CastMember toCastMember(TMDBCredits.TMDBCastMember member) {
        return CastMember.builder()
                .name(member.name())
                .knownForDepartment(member.knownForDepartment())
                .profilePath(member.profilePath())
                .character(member.character())
                .build();
    }

    private CastMember toCastMember(TMDBAggregateCredits.TMDBAggregateCastMember member) {
        String characters = member.roles() != null
                ? member.roles().stream()
                        .map(TMDBAggregateCredits.TMDBAggregateCastMember.Role::character)
                        .collect(Collectors.joining(" / "))
                : null;
        return CastMember.builder()
                .name(member.name())
                .knownForDepartment(member.knownForDepartment())
                .profilePath(member.profilePath())
                .character(characters)
                .build();
    }

    private SeriesDetailsResponse.Season toSeason(TMDBSeason season, SeasonWatchInfo watchInfo) {
        return SeriesDetailsResponse.Season.builder()
                .seasonNumber(season.seasonNumber())
                .name(season.name())
                .overview(season.overview())
                .posterPath(season.posterPath())
                .releaseDate(season.airDate())
                .episodeCount(season.episodeCount())
                .voteAverage(season.voteAverage())
                .watchInfo(watchInfo)
                .build();
    }

    private SeasonDetailsResponse.SeasonEpisode toSeasonEpisode(TMDBSeasonDetails.TMDBEpisode episode, EpisodeWatchInfo watchInfo) {
        return SeasonDetailsResponse.SeasonEpisode.builder()
                .externalId(episode.id())
                .title(episode.name())
                .overview(episode.overview())
                .releaseDate(episode.airDate())
                .episodeNumber(episode.episodeNumber())
                .seasonNumber(episode.seasonNumber())
                .stillPath(episode.stillPath())
                .runtime(episode.runtime())
                .voteAverage(episode.voteAverage())
                .watchInfo(watchInfo)
                .build();
    }

    private WatchProviders toWatchProviders(TMDBWatchProviders watchProviders, String country) {
        TMDBWatchProviders.CountryOffers offers = watchProviders != null && watchProviders.results() != null
                ? watchProviders.results().get(country) : null;
        if (offers == null) {
            return WatchProviders.builder().country(country).build();
        }
        return WatchProviders.builder()
                .country(country)
                .link(offers.link())
                .flatrate(toProviders(offers.flatrate()))
                .free(toProviders(offers.free()))
                .ads(toProviders(offers.ads()))
                .rent(toProviders(offers.rent()))
                .buy(toProviders(offers.buy()))
                .build();
    }

    private List<WatchProviders.WatchProvider> toProviders(List<TMDBWatchProviders.TMDBProvider> providers) {
        if (providers == null) {
            return List.of();
        }
        return providers.stream()
                .sorted(Comparator.comparingInt(TMDBWatchProviders.TMDBProvider::displayPriority))
                .map(p -> new WatchProviders.WatchProvider(p.providerId(), p.providerName(), p.logoPath()))
                .toList();
    }

    private String findTrailerKey(TMDBVideos videos) {
        if (videos == null || videos.results() == null) {
            return null;
        }
        List<TMDBVideos.TMDBVideo> trailers = videos.results().stream()
                .filter(v -> "YouTube".equals(v.site()) && "Trailer".equals(v.type()))
                .toList();
        return trailers.stream()
                .filter(TMDBVideos.TMDBVideo::official)
                .findFirst()
                .or(() -> trailers.stream().findFirst())
                .map(TMDBVideos.TMDBVideo::key)
                .orElse(null);
    }
}
