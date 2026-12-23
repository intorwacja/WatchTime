package com.intor.watchtime.repository;

import com.intor.watchtime.entity.User;
import com.intor.watchtime.repository.projection.UserCountsProjection;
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
}
