package com.intor.watchtime.repository;

import com.intor.watchtime.dto.response.media.SeriesWatchInfo;
import com.intor.watchtime.dto.response.WatchedViewResponse;
import com.intor.watchtime.dto.response.media.MovieWatchInfo;
import com.intor.watchtime.repository.projection.*;
import com.intor.watchtime.entity.Provider;
import com.intor.watchtime.entity.Watch;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface WatchRepository extends JpaRepository<Watch, UUID> {

    Optional<Watch> findByIdAndUserId(UUID id, UUID userId);

    long countByUserIdAndMediaIdAndEpisodeIsNull(UUID userId, UUID mediaId);

    long countByUserIdAndEpisodeId(UUID userId, UUID episodeId);

    @Query("""
    SELECT new com.intor.watchtime.repository.projection.UserStatsProjection(
        coalesce(SUM(CASE WHEN e IS NULL THEN m.runtimeMinutes ELSE e.runtimeMinutes END), 0),
        COUNT(CASE WHEN e IS NULL THEN 1 END),
        COUNT(CASE WHEN e IS NOT NULL THEN 1 END),
        COUNT(DISTINCT m.id),
        MIN(w.watchedAt),
        COUNT(CASE WHEN e IS NULL AND w.watchedAt >= :monthStart THEN 1 END),
        coalesce(SUM(CASE WHEN w.watchedAt >= :weekStart
                          THEN (CASE WHEN e IS NULL THEN m.runtimeMinutes ELSE e.runtimeMinutes END)
                     END), 0),
        coalesce(SUM(CASE WHEN w.watchedAt >= :lastWeekStart AND w.watchedAt < :weekStart
                          THEN (CASE WHEN e IS NULL THEN m.runtimeMinutes ELSE e.runtimeMinutes END)
                     END), 0),
        coalesce(SUM(CASE WHEN w.watchedAt >= :thirtyDaysStart
                          THEN (CASE WHEN e IS NULL THEN m.runtimeMinutes ELSE e.runtimeMinutes END)
                     END), 0)
    )
    FROM Watch w
    JOIN w.media m
    LEFT JOIN w.episode e
    WHERE w.user.id = :userId
""")
    UserStatsProjection findUserStats(@Param("userId") UUID userId,
                                      @Param("monthStart") Instant monthStart,
                                      @Param("weekStart") Instant weekStart,
                                      @Param("lastWeekStart") Instant lastWeekStart,
                                      @Param("thirtyDaysStart") Instant thirtyDaysStart);

    @Query(nativeQuery = true, value = """
      WITH days AS (
          SELECT DISTINCT (w.watched_at AT TIME ZONE 'UTC' AT TIME ZONE :zone)::date AS d
          FROM watches w
          WHERE w.user_id = :userId
      ),
      marked AS (
          SELECT d, lead(d) OVER (ORDER BY d DESC) AS next_older
          FROM days
      )
      SELECT (SELECT max(d) FROM days) AS "lastWatchedDay",
             max(d) AS "streakStart"
      FROM marked
      WHERE next_older IS NULL OR next_older < d - 1
      """)
    Optional<UserStreakProjection> findStreakBounds(@Param("userId") UUID userId,
                                                    @Param("zone") String zone);

    @Query(nativeQuery = true, value = """
      SELECT (w.watched_at AT TIME ZONE 'UTC' AT TIME ZONE :zone)::date AS "day",
             coalesce(SUM(CASE WHEN w.episode_id IS NULL
                               THEN m.runtime_minutes ELSE e.runtime_minutes END), 0) AS "minutes"
      FROM watches w
      JOIN media m ON m.id = w.media_id
      LEFT JOIN episodes e ON e.id = w.episode_id
      WHERE w.user_id = :userId
        AND w.watched_at >= :from
      GROUP BY "day"
      ORDER BY "day"
      """)
    List<DailyMinutesProjection> findDailyMinutes(@Param("userId") UUID userId,
                                                  @Param("zone") String zone,
                                                  @Param("from") Instant from);

    @Query("""
      SELECT DISTINCT w.episode.id FROM Watch w
      WHERE w.user.id = :userId
        AND w.episode.id IN :episodeIds
  """)
    Set<UUID> findWatchedEpisodeIds(@Param("episodeIds") Set<UUID> episodeIds,
                                    @Param("userId") UUID userId);

    @Query("""
      SELECT DISTINCT m.externalShowId FROM Watch w JOIN w.media m
      WHERE m.provider = :provider
        AND m.externalShowId IN :externalIds
        AND m.isMovie = :isMovie
        AND w.user.id = :userId
  """)
    Set<Long> findWatchedExternalIds(@Param("externalIds") Set<Long> externalIds,
                                     @Param("provider") Provider provider,
                                     @Param("isMovie") boolean isMovie,
                                     @Param("userId") UUID userId);

    @Modifying
    @Query(nativeQuery = true, value = """
      DELETE FROM watches
      WHERE id = (
          SELECT id FROM watches
          WHERE media_id = :mediaId
            AND user_id = :userId
          ORDER BY watched_at DESC
          LIMIT 1
      )
      """)
    long deleteLastByMediaId(@Param("mediaId") UUID mediaId, @Param("userId") UUID userId);

    @Modifying
    @Query(nativeQuery = true, value = """
      DELETE FROM watches
      WHERE id = (
          SELECT w.id FROM watches w
          JOIN episodes e ON e.id = w.episode_id
          WHERE w.media_id = :mediaId
            AND w.user_id = :userId
            AND e.season_number = :seasonNumber
            AND e.episode_number = :episodeNumber
          ORDER BY w.watched_at DESC
          LIMIT 1
      )
      """)
    long deleteLastEpisodeWatch(@Param("mediaId") UUID mediaId,
                                @Param("userId") UUID userId,
                                int seasonNumber,
                                int episodeNumber);

    @Modifying
    @Query("DELETE FROM Watch w WHERE w.media.id = :mediaId AND w.user.id = :userId")
    long deleteAllByMediaIdAndUserId(@Param("mediaId") UUID mediaId, @Param("userId") UUID userId);

    @Query(value = """
            SELECT new com.intor.watchtime.dto.response.WatchedViewResponse(
                m.id,
                m.externalShowId,
                m.title,
                m.posterPath,
                m.isMovie,
                COUNT(DISTINCT( COALESCE(w.episode.id, w.id))),
                m.numberOfEpisodes,
                MAX(w.watchedAt),
                MAX(CASE WHEN w.episode IS NULL THEN w.rating END)
            )
            FROM Watch w JOIN w.media m
            WHERE w.user.id = :userId
            GROUP BY m.id, m.title, m.posterPath, m.isMovie, m.numberOfEpisodes
            ORDER BY MAX(w.watchedAt) DESC
            """,
            countQuery = """
            SELECT COUNT(DISTINCT w.media.id)
            FROM Watch w
            WHERE w.user.id = :userId
            """)
    Page<WatchedViewResponse> findWatchedLibrary(@Param("userId") UUID userId, Pageable pageable);

    @Query("""
      SELECT new com.intor.watchtime.dto.response.media.MovieWatchInfo(
          m.id,
          MAX(w.watchedAt),
          COUNT(w)
      )
      FROM Watch w JOIN w.media m
      WHERE m.provider = :provider
        AND m.externalShowId = :externalMediaId
        AND m.isMovie = true
        AND w.user.id = :userId
      GROUP BY m.id
  """)
    Optional<MovieWatchInfo> findMovieWatchInfo(
            @Param("externalMediaId") Long externalMediaId,
            @Param("provider") Provider provider,
            @Param("userId") UUID userId);

    @Query("""
      SELECT new com.intor.watchtime.dto.response.media.SeriesWatchInfo(
          m.id,
          MAX(w.watchedAt)
      )
      FROM Watch w JOIN w.media m
      WHERE m.provider = :provider
        AND m.externalShowId = :externalMediaId
        AND m.isMovie = false
        AND w.user.id = :userId
      GROUP BY m.id
  """)
    Optional<SeriesWatchInfo> findSeriesWatchInfo(@Param("externalMediaId") long externalMediaId,
                                                 @Param("provider") Provider provider,
                                                 @Param("userId") UUID userId);

    @Query("""
      SELECT new com.intor.watchtime.repository.projection.SeasonWatchInfoProjection(
          w.episode.seasonNumber,
          COUNT(DISTINCT w.episode.id)
      )
      FROM Watch w
      WHERE w.episode IS NOT NULL
        AND w.media.provider = :provider
        AND w.media.externalShowId = :externalMediaId
        AND w.user.id = :userId
      GROUP BY w.episode.seasonNumber
  """)
    List<SeasonWatchInfoProjection> findSeasonWatchInfos(@Param("externalMediaId") Long externalMediaId,
                                                         @Param("provider") Provider provider,
                                                         @Param("userId") UUID userId);

    @Query("""
      SELECT new com.intor.watchtime.repository.projection.EpisodeWatchInfoProjection(
          w.episode.id,
          w.episode.episodeNumber,
          MAX(w.watchedAt),
          COUNT(w.id)
      )
      FROM Watch w
      WHERE w.episode IS NOT NULL
        AND w.media.provider = :provider
        AND w.media.externalShowId = :externalMediaId
        AND w.episode.seasonNumber = :seasonNumber
        AND w.user.id = :userId
      GROUP BY w.episode.id, w.episode.episodeNumber
  """)
    List<EpisodeWatchInfoProjection> findEpisodeWatchInfosInSeason(@Param("externalMediaId") Long externalMediaId,
                                                                   @Param("provider") Provider provider,
                                                                   @Param("seasonNumber") Integer seasonNumber,
                                                                   @Param("userId") UUID userId);

    @Query("SELECT MAX(w.watchedAt) FROM Watch w WHERE w.media.id = :mediaId AND w.user.id = :userId")
    Optional<Instant> findMovieLatestWatch(@Param("mediaId") UUID mediaId, @Param("userId") UUID userId);

    @Query("""
        SELECT MAX(w.watchedAt)
        FROM Watch w
        WHERE w.media.id = :mediaId
            AND w.episode.seasonNumber = :seasonNumber
            AND w.episode.episodeNumber = :episodeNumber
            AND w.user.id = :userId
    """)
    Optional<Instant> findEpisodeLatestWatch(@Param("mediaId") UUID mediaId,
                                             @Param("seasonNumber") int seasonNumber,
                                             @Param("episodeNumber") int episodeNumber,
                                             @Param("userId") UUID userId);

    @Query("""
    SELECT new com.intor.watchtime.repository.projection.AdminWatchTotalsProjection(
        COUNT(DISTINCT w.user.id),
        COUNT(CASE WHEN e IS NULL THEN 1 END),
        COUNT(CASE WHEN e IS NOT NULL THEN 1 END),
        coalesce(SUM(CASE WHEN e IS NULL THEN m.runtimeMinutes ELSE e.runtimeMinutes END), 0)
    )
    FROM Watch w
    JOIN w.media m
    LEFT JOIN w.episode e
    WHERE w.watchedAt >= :from
""")
    AdminWatchTotalsProjection findTotalsSince(@Param("from") Instant from);

    @Query("""
    SELECT new com.intor.watchtime.repository.projection.TopTitleProjection(
        m.title, m.isMovie, COUNT(DISTINCT w.user.id)
    )
    FROM Watch w
    JOIN w.media m
    WHERE w.watchedAt >= :from
    GROUP BY m.id, m.title, m.isMovie
    ORDER BY COUNT(DISTINCT w.user.id) DESC, MAX(w.watchedAt) DESC
""")
    List<TopTitleProjection> findTopTitles(@Param("from") Instant from, Limit limit);

    @Query(nativeQuery = true, value = """
  SELECT d.day::date AS "day",
         COUNT(w.id) FILTER (WHERE w.episode_id IS NULL) AS "movies",
         COUNT(w.episode_id) AS "episodes"
  FROM generate_series(CAST(:fromDay AS date), CAST(:toDay AS date), interval '1 day') AS d(day)
  LEFT JOIN watches w
         ON w.watched_at >= :from
        AND (w.watched_at AT TIME ZONE 'UTC' AT TIME ZONE :zone)::date = d.day::date
  GROUP BY d.day
  ORDER BY d.day
  """)
    List<DailyWatchesProjection> findDailyWatches(@Param("zone") String zone,
                                                  @Param("fromDay") LocalDate fromDay,
                                                  @Param("toDay") LocalDate toDay,
                                                  @Param("from") Instant from);
}
