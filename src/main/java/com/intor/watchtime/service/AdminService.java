package com.intor.watchtime.service;

import com.intor.watchtime.config.auth.Auth0ManagementClient;
import com.intor.watchtime.dto.response.AdminStatsResponse;
import com.intor.watchtime.dto.response.AdminUserPageResponse;
import com.intor.watchtime.entity.AdminUserStats;
import com.intor.watchtime.entity.Role;
import com.intor.watchtime.entity.SignInMethod;
import com.intor.watchtime.entity.User;
import com.intor.watchtime.exception.InvalidRequestException;
import com.intor.watchtime.exception.ResourceNotFoundException;
import com.intor.watchtime.exception.SelfModificationException;
import com.intor.watchtime.mapper.AdminUserMapper;
import com.intor.watchtime.repository.AdminUserStatsRepository;
import com.intor.watchtime.repository.UserRepository;
import com.intor.watchtime.repository.WatchRepository;
import com.intor.watchtime.repository.projection.AdminWatchTotalsProjection;
import com.intor.watchtime.repository.projection.UserCountsProjection;
import com.intor.watchtime.service.auth.Auth0PasswordService;
import com.intor.watchtime.service.auth.UserSessionService;
import com.intor.watchtime.util.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService {
    private final UserRepository userRepository;
    private final WatchRepository watchRepository;
    private final AdminUserMapper adminUserMapper;
    private final AdminUserStatsRepository adminUserStatsRepository;
    private final CurrentUserService currentUserService;
    private final UserSessionService userSessionService;
    private final Auth0PasswordService auth0PasswordService;
    private final UserService userService;
    private final Auth0ManagementClient auth0ManagementClient;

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
                .map(t -> new AdminStatsResponse.TopTitleResponse(t.title(), t.isMovie(), t.viewers()))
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

    @Transactional(readOnly = true)
    public AdminUserPageResponse getUsers(String q, UserFilter filter, Pageable pageable) {
        Pageable sorted = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                toUserSort(pageable.getSort()));

        Page<AdminUserStats> users = adminUserStatsRepository.search(
                "%" + q.trim().toLowerCase(Locale.ROOT) + "%",
                filter == UserFilter.ADMINS,
                filter == UserFilter.BLOCKED,
                sorted);

        return adminUserMapper.toPageResponse(users, userRepository.countUsersByFilter());
    }

    private static Sort toUserSort(Sort requested) {
        Sort.Order order = requested.stream().findFirst().orElse(Sort.Order.desc("joined"));
        Sort.Direction direction = order.getDirection();

        Sort sort = switch (order.getProperty()) {
            case "joined" -> Sort.by(direction, "createdAt");
            case "name" -> Sort.by(new Sort.Order(direction, "displayName").ignoreCase());
            case "watches" -> Sort.by(direction, "watches");
            case "minutes" -> Sort.by(direction, "minutesWatched");
            case "lastWatched" -> Sort.by("neverWatched").and(Sort.by(direction, "lastWatchedAt"));
            default -> throw new InvalidRequestException("Unknown sort field: " + order.getProperty());
        };

        return sort.and(Sort.by("id"));
    }

    @Transactional
    public void updateRole(UUID userId, Role role) {
        User user = getOtherUser(userId);
        user.setRole(role);
        log.info("Updated role: {} for user {}", role, userId);
    }

    public void signOutEverywhere(UUID userId) {
        User user = getOtherUser(userId);
        int ended = userSessionService.endAllSessions(user);
        log.info("Signed out user {} from {} sessions", userId, ended);
    }

    @Transactional
    public void updateBlocked(UUID userId, boolean blocked) {
        User user = getOtherUser(userId);
        user.setBlocked(blocked);

        if (blocked) {
            userSessionService.endAllSessions(user);
        }

        log.info("Set blocked: {} for user {}", blocked, userId);
    }

    public void forcePasswordReset(UUID userId) {
        User user = getOtherUser(userId);
        if (SignInMethod.from(user.getSubject()) != SignInMethod.PASSWORD) {
            throw new InvalidRequestException("This user does not sign in with a password");
        }
        if (userRepository.existsBlocked(user.getIssuer(), user.getSubject(), user.getEmail())) {
            throw new InvalidRequestException("This user is blocked and cannot sign in");
        }

        auth0PasswordService.invalidatePassword(user);
        userSessionService.endAllSessions(user);
        auth0PasswordService.sendResetEmail(user);
        log.info("Forced password reset for user {}", userId);
    }

    @Transactional
    public void deleteUser(UUID userId) {
        User user = getOtherUser(userId);
        if (!user.isBlocked()) {
            throw new InvalidRequestException("Block the user before deleting the account");
        }

        auth0ManagementClient.deleteUser(user.getSubject());
        userSessionService.endAllSessions(user);
        userService.delete(userId);
        log.info("Deleted user {}", userId);
    }

    private User getOtherUser(UUID userId) {
        if (currentUserService.get().getId().equals(userId)) {
            throw new SelfModificationException();
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }
}
