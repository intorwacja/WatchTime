package com.intor.watchtime.service;

import com.intor.watchtime.dto.response.AdminStatsResponse;
import com.intor.watchtime.exception.InvalidRequestException;
import com.intor.watchtime.repository.UserRepository;
import com.intor.watchtime.repository.WatchRepository;
import com.intor.watchtime.repository.projection.AdminWatchTotalsProjection;
import com.intor.watchtime.repository.projection.UserCountsProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminService {
    private final UserRepository userRepository;
    private final WatchRepository watchRepository;

    @Transactional(readOnly = true)
    public AdminStatsResponse getStats(String zone, int days) {
        if (!ZoneId.getAvailableZoneIds().contains(zone)) {
            throw new InvalidRequestException("Unknown time zone: " + zone + ". Use a region id like Europe/Warsaw");
        }

        ZoneId zoneId = ZoneId.of(zone);
        LocalDate today = LocalDate.now(zoneId);
        LocalDate fromDay = LocalDate.now(zoneId).minusDays(days - 1L);
        Instant from = fromDay.atStartOfDay(zoneId).toInstant();

        UserCountsProjection userCountsProjection = userRepository.countUsersSince(from);
        AdminWatchTotalsProjection adminWatchTotalsProjection = watchRepository.findTotalsSince(from);
        List<AdminStatsResponse.TopTitleResponse> topTitles = watchRepository.findTopTitles(from, Limit.of(5)).stream()
                .map(t -> new AdminStatsResponse.TopTitleResponse(t.title(), t.isMovie(), t.watches()))
                .toList();
        List<AdminStatsResponse.DailyWatchesResponse> dailyWatches = watchRepository
                .findDailyWatches(zoneId.getId(), fromDay, today, from).stream()
                .map(d -> new AdminStatsResponse.DailyWatchesResponse(d.getDay(), d.getMovies(), d.getEpisodes()))
                .toList();

        return AdminStatsResponse.builder()
                .users(userCountsProjection.users())
                .newUsers(userCountsProjection.newUsers())
                .activeUsers(adminWatchTotalsProjection.activeUsers())
                .watchedMovies(adminWatchTotalsProjection.movies())
                .watchedEpisodes(adminWatchTotalsProjection.episodes())
                .totalMinutesWatched(adminWatchTotalsProjection.minutesWatched())
                .topTitles(topTitles)
                .dailyWatches(dailyWatches).build();

    }
}
