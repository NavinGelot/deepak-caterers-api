package com.deepakcaterers.api.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    /** Login accepts either the username (case-insensitive) or the mobile number. Deleted users never match. */
    @Query("""
            select u from AppUser u
            where u.deletedAt is null
              and (u.username = lower(trim(:login)) or u.mobile = trim(:login))
            """)
    Optional<AppUser> findByLogin(@Param("login") String login);

    List<AppUser> findAllByDeletedAtIsNullOrderByDisplayNameAsc();

    Optional<AppUser> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByUsernameAndDeletedAtIsNull(String username);

    boolean existsByUsernameAndDeletedAtIsNullAndIdNot(String username, Long id);

    boolean existsByMobileAndDeletedAtIsNull(String mobile);

    boolean existsByMobileAndDeletedAtIsNullAndIdNot(String mobile, Long id);

    long countByDeletedAtIsNull();

    /** Used on every request: a token only works while its user can still log in. */
    boolean existsByIdAndActiveTrueAndDeletedAtIsNull(Long id);
}
