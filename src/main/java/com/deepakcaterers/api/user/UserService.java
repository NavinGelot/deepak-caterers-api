package com.deepakcaterers.api.user;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.user.UserDtos.ChangeOwnPasswordRequest;
import com.deepakcaterers.api.user.UserDtos.CreateUserRequest;
import com.deepakcaterers.api.user.UserDtos.UpdateUserRequest;
import com.deepakcaterers.api.user.UserDtos.UserResponse;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User management. Every logged-in user may manage users (no roles), so the safety rules
 * live here: you can't delete yourself, a protected user can't be deleted, and at least
 * one user always remains.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<UserResponse> list(Long currentUserId) {
        return users.findAllByDeletedAtIsNullOrderByDisplayNameAsc().stream()
                .map(u -> UserResponse.of(u, currentUserId))
                .toList();
    }

    @Transactional
    public UserResponse create(CreateUserRequest req, Long currentUserId) {
        String username = AppUser.normalizeUsername(req.username());
        String mobile = AppUser.normalizeMobile(req.mobile());
        if (users.existsByUsernameAndDeletedAtIsNull(username)) {
            throw usernameTaken();
        }
        if (mobile != null && users.existsByMobileAndDeletedAtIsNull(mobile)) {
            throw mobileTaken();
        }
        AppUser saved = users.save(new AppUser(username, mobile, req.name(), passwordEncoder.encode(req.password())));
        log.info("User {} created '{}'", currentUserId, saved.getUsername());
        return UserResponse.of(saved, currentUserId);
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest req, Long currentUserId) {
        AppUser user = find(id);
        String username = AppUser.normalizeUsername(req.username());
        String mobile = AppUser.normalizeMobile(req.mobile());
        if (users.existsByUsernameAndDeletedAtIsNullAndIdNot(username, id)) {
            throw usernameTaken();
        }
        if (mobile != null && users.existsByMobileAndDeletedAtIsNullAndIdNot(mobile, id)) {
            throw mobileTaken();
        }
        user.updateDetails(req.name(), username, mobile);
        return UserResponse.of(user, currentUserId);
    }

    @Transactional
    public void resetPassword(Long id, String newPassword, Long currentUserId) {
        AppUser user = find(id);
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        log.info("User {} reset the password of '{}'", currentUserId, user.getUsername());
    }

    @Transactional
    public UserResponse setDeleteLocked(Long id, boolean locked, Long currentUserId) {
        AppUser user = find(id);
        user.setDeleteLocked(locked);
        log.info("User {} {} '{}'", currentUserId, locked ? "protected" : "unprotected", user.getUsername());
        return UserResponse.of(user, currentUserId);
    }

    @Transactional
    public void delete(Long id, Long currentUserId) {
        AppUser user = find(id);
        if (user.getId().equals(currentUserId)) {
            throw ApiException.conflict("CANNOT_DELETE_SELF", "You cannot delete your own account");
        }
        if (user.isDeleteLocked()) {
            throw ApiException.conflict("USER_DELETE_LOCKED", "This user is protected. Remove protection first");
        }
        if (users.countByDeletedAtIsNull() <= 1) {
            throw ApiException.conflict("LAST_USER", "At least one user must remain");
        }
        user.markDeleted(clock.instant());
        log.info("User {} deleted '{}'", currentUserId, user.getUsername());
    }

    @Transactional
    public void changeOwnPassword(Long currentUserId, ChangeOwnPasswordRequest req) {
        AppUser me = find(currentUserId);
        if (!passwordEncoder.matches(req.currentPassword(), me.getPasswordHash())) {
            throw ApiException.badRequest("WRONG_CURRENT_PASSWORD", "Current password is not correct");
        }
        me.changePasswordHash(passwordEncoder.encode(req.newPassword()));
    }

    private AppUser find(Long id) {
        return users.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
    }

    private static ApiException usernameTaken() {
        return ApiException.conflict("USERNAME_TAKEN", "Username already in use");
    }

    private static ApiException mobileTaken() {
        return ApiException.conflict("MOBILE_TAKEN", "Mobile number already in use");
    }
}
