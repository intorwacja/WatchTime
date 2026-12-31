package com.intor.watchtime.mapper;

import com.intor.watchtime.dto.response.media.MediaResponse;
import com.intor.watchtime.dto.response.media.MovieDetailsResponse;
import com.intor.watchtime.dto.response.media.SeriesDetailsResponse;
import com.intor.watchtime.dto.response.media.WatchProviders;
import com.intor.watchtime.dto.response.media.tmdb.TMDBMovieDetailsResponse;
import com.intor.watchtime.dto.response.media.tmdb.TMDBResponse;
import com.intor.watchtime.dto.response.media.tmdb.TMDBSeriesDetailsResponse;
import com.intor.watchtime.dto.response.media.tmdb.TMDBVideos;
import com.intor.watchtime.dto.response.media.tmdb.TMDBWatchProviders;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TMDBMediaMapperTest {

    private final TMDBMediaMapper mapper = new TMDBMediaMapper();

    @Test
    @DisplayName("a film is described by its title and release date")
    void mapsMovieFieldsFromTheMovieShape() {
        TMDBResponse.TMDBMovieResponse movie = TMDBResponse.TMDBMovieResponse.builder()
                .id(603L)
                .title("The Matrix")
                .releaseDate("1999-03-30")
                .mediaType("movie")
                .voteAverage(8.2)
                .build();

        MediaResponse result = mapper.toMediaResponse(movie, Set.of());

        assertThat(result.title()).isEqualTo("The Matrix");
        assertThat(result.releaseDate()).isEqualTo("1999-03-30");
        assertThat(result.watched()).isFalse();
    }

    @Test
    @DisplayName("a series is described by its name and first air date")
    void mapsSeriesFieldsFromTheSeriesShape() {
        TMDBResponse.TMDBSeriesResponse series = TMDBResponse.TMDBSeriesResponse.builder()
                .id(1396L)
                .name("Breaking Bad")
                .firstAirDate("2008-01-20")
                .mediaType("tv")
                .voteAverage(8.9)
                .build();

        MediaResponse result = mapper.toMediaResponse(series, Set.of());

        assertThat(result.title()).isEqualTo("Breaking Bad");
        assertThat(result.releaseDate()).isEqualTo("2008-01-20");
    }

    @Test
    @DisplayName("titles the viewer has already watched are flagged as such")
    void flagsAlreadyWatchedTitles() {
        TMDBResponse.TMDBMovieResponse movie = TMDBResponse.TMDBMovieResponse.builder()
                .id(603L)
                .title("The Matrix")
                .build();

        assertThat(mapper.toMediaResponse(movie, Set.of(603L)).watched()).isTrue();
        assertThat(mapper.toMediaResponse(movie, Set.of(1396L)).watched()).isFalse();
    }

    @Test
    @DisplayName("details survive a provider response that omits every optional section")
    void toleratesMissingOptionalSections() {
        TMDBMovieDetailsResponse movie = new TMDBMovieDetailsResponse(
                "The Matrix", "overview", 136, 8.2, 100, "1999-03-30", null, null, null, null, null);
        TMDBSeriesDetailsResponse series = new TMDBSeriesDetailsResponse(
                "Breaking Bad", "overview", 8.9, 100, "2008-01-20", null, null, 5, 62, null, null, null, null);

        MovieDetailsResponse movieResult = mapper.toMovieDetailsResponse(movie, null, "PL");
        SeriesDetailsResponse seriesResult = mapper.toSeriesDetailsResponse(series, null, Map.of(), "PL");

        assertThat(movieResult.cast()).isEmpty();
        assertThat(seriesResult.cast()).isEmpty();
        assertThat(seriesResult.seasons()).isEmpty();
        assertThat(movieResult.watchProviders()).isEqualTo(noProvidersIn());
        assertThat(seriesResult.watchProviders()).isEqualTo(noProvidersIn());
        assertThat(movieResult.trailerKey()).isNull();
        assertThat(seriesResult.trailerKey()).isNull();
    }

    @Test
    @DisplayName("an official YouTube trailer wins over an earlier unofficial one")
    void prefersOfficialTrailer() {
        assertThat(trailerKeyFor(
                video("teaser", "YouTube", "Teaser", true),
                video("vimeo", "Vimeo", "Trailer", true),
                video("fan", "YouTube", "Trailer", false),
                video("official", "YouTube", "Trailer", true))).isEqualTo("official");
    }

    @Test
    @DisplayName("an unofficial YouTube trailer is used when there is no official one")
    void fallsBackToUnofficialTrailer() {
        assertThat(trailerKeyFor(
                video("teaser", "YouTube", "Teaser", true),
                video("fan", "YouTube", "Trailer", false))).isEqualTo("fan");
    }

    @Test
    @DisplayName("teasers and videos outside YouTube do not count as a trailer")
    void returnsNoTrailerWhenNothingMatches() {
        assertThat(trailerKeyFor(
                video("teaser", "YouTube", "Teaser", true),
                video("vimeo", "Vimeo", "Trailer", true))).isNull();
    }

    @Test
    @DisplayName("a series gets its trailer too")
    void mapsSeriesTrailer() {
        TMDBSeriesDetailsResponse series = new TMDBSeriesDetailsResponse(
                "Breaking Bad", "overview", 8.9, 100, "2008-01-20", null, null, 5, 62, null, null, null,
                new TMDBVideos(List.of(video("official", "YouTube", "Trailer", true))));

        assertThat(mapper.toSeriesDetailsResponse(series, null, Map.of(), "PL").trailerKey()).isEqualTo("official");
    }

    @Test
    @DisplayName("only the providers from the viewer's country are returned, most important first")
    void picksProvidersFromTheGivenCountry() {
        TMDBWatchProviders watchProviders = new TMDBWatchProviders(Map.of(
                "PL", new TMDBWatchProviders.CountryOffers("https://tmdb/pl",
                        List.of(provider(2, "Second", 7), provider(1, "First", 3)), null, null,
                        List.of(provider(3, "Rental", 1)), null),
                "US", new TMDBWatchProviders.CountryOffers("https://tmdb/us",
                        List.of(provider(4, "American", 0)), null, null, null, null)));

        WatchProviders result = mapper.toMovieDetailsResponse(movieWith(watchProviders), null, "PL").watchProviders();

        assertThat(result.country()).isEqualTo("PL");
        assertThat(result.link()).isEqualTo("https://tmdb/pl");
        assertThat(result.flatrate()).extracting(WatchProviders.WatchProvider::name).containsExactly("First", "Second");
        assertThat(result.rent()).extracting(WatchProviders.WatchProvider::name).containsExactly("Rental");
        assertThat(result.free()).isEmpty();
        assertThat(result.ads()).isEmpty();
        assertThat(result.buy()).isEmpty();
    }

    @Test
    @DisplayName("a title unavailable in the viewer's country has no providers")
    void returnsNoProvidersWhenCountryIsMissing() {
        TMDBWatchProviders watchProviders = new TMDBWatchProviders(Map.of(
                "US", new TMDBWatchProviders.CountryOffers("https://tmdb/us",
                        List.of(provider(4, "American", 0)), null, null, null, null)));

        assertThat(mapper.toMovieDetailsResponse(movieWith(watchProviders), null, "PL").watchProviders())
                .isEqualTo(noProvidersIn());
    }

    private static TMDBMovieDetailsResponse movieWith(TMDBWatchProviders watchProviders) {
        return new TMDBMovieDetailsResponse(
                "The Matrix", "overview", 136, 8.2, 100, "1999-03-30", null, null, null, watchProviders, null);
    }

    private String trailerKeyFor(TMDBVideos.TMDBVideo... videos) {
        TMDBMovieDetailsResponse movie = new TMDBMovieDetailsResponse(
                "The Matrix", "overview", 136, 8.2, 100, "1999-03-30", null, null, null, null,
                new TMDBVideos(List.of(videos)));
        return mapper.toMovieDetailsResponse(movie, null, "PL").trailerKey();
    }

    private static TMDBVideos.TMDBVideo video(String key, String site, String type, boolean official) {
        return new TMDBVideos.TMDBVideo(key, site, type, official);
    }

    private static TMDBWatchProviders.TMDBProvider provider(long id, String name, int displayPriority) {
        return new TMDBWatchProviders.TMDBProvider(id, name, "/logo.png", displayPriority);
    }

    private static WatchProviders noProvidersIn() {
        return new WatchProviders("PL", null, List.of(), List.of(), List.of(), List.of(), List.of());
    }
}
