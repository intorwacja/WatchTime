package com.intor.watchtime.entity;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "admin_user_stats")
@Getter
public class AdminUserStats {

    @Id
    private UUID id;
    private String subject;
    private String displayName;
    private String email;
    private String pictureUrl;

    @Enumerated(EnumType.STRING)
    private Role role;

    private boolean blocked;
    private Instant createdAt;
    private Instant lastWatchedAt;
    private boolean neverWatched;
    private long watches;
    private long minutesWatched;
}
