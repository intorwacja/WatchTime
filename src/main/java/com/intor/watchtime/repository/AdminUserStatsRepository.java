package com.intor.watchtime.repository;

import com.intor.watchtime.entity.AdminUserStats;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface AdminUserStatsRepository extends Repository<AdminUserStats, UUID> {
    @Query("""
        SELECT s FROM AdminUserStats s
        WHERE LOWER(CONCAT(coalesce(s.displayName, ''), ' ', coalesce(s.email, ''))) LIKE :pattern
          AND (:adminsOnly = false OR s.role = com.intor.watchtime.entity.Role.ADMIN)
          AND (:blockedOnly = false OR s.blocked = true)
        """)
    Page<AdminUserStats> search(@Param("pattern") String pattern,
                                @Param("adminsOnly") boolean adminsOnly,
                                @Param("blockedOnly") boolean blockedOnly,
                                Pageable pageable);
}
