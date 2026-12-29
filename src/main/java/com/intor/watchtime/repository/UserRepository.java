package com.intor.watchtime.repository;

import com.intor.watchtime.entity.User;
import com.intor.watchtime.repository.projection.UserCountsProjection;
import com.intor.watchtime.repository.projection.UserFilterCountsProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByIssuerAndSubject(String issuer, String subject);

    @Query("""
    SELECT new com.intor.watchtime.repository.projection.UserCountsProjection(
        COUNT(u),
        COUNT(CASE WHEN u.createdAt >= :from THEN 1 END)
    )
    FROM User u
""")
    UserCountsProjection countUsersSince(@Param("from") Instant from);


    @Query("""
    SELECT new com.intor.watchtime.repository.projection.UserFilterCountsProjection(
        COUNT(u),
        COUNT(CASE WHEN u.role = com.intor.watchtime.entity.Role.ADMIN THEN 1 END),
        COUNT(CASE WHEN u.blocked = true THEN 1 END)
    )
    FROM User u
    """)
    UserFilterCountsProjection countUsersByFilter();

    @Query("""
    SELECT COUNT(u) > 0
    FROM User u
    WHERE u.blocked = true
      AND ((u.issuer = :issuer AND u.subject = :subject) OR LOWER(u.email) = LOWER(:email))
    """)
    boolean existsBlocked(@Param("issuer") String issuer,
                          @Param("subject") String subject,
                          @Param("email") String email);
}
