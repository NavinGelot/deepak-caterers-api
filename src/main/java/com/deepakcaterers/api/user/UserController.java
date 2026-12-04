package com.deepakcaterers.api.user;

import com.deepakcaterers.api.user.UserDtos.CreateUserRequest;
import com.deepakcaterers.api.user.UserDtos.DeleteLockRequest;
import com.deepakcaterers.api.user.UserDtos.ResetPasswordRequest;
import com.deepakcaterers.api.user.UserDtos.UpdateUserRequest;
import com.deepakcaterers.api.user.UserDtos.UserResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** User management – available to every logged-in user (no roles). */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public List<UserResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return userService.list(currentUserId(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest req, @AuthenticationPrincipal Jwt jwt) {
        return userService.create(req, currentUserId(jwt));
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest req,
                               @AuthenticationPrincipal Jwt jwt) {
        return userService.update(id, req, currentUserId(jwt));
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest req,
                              @AuthenticationPrincipal Jwt jwt) {
        userService.resetPassword(id, req.newPassword(), currentUserId(jwt));
    }

    /** Protect / unprotect from deletion. */
    @PutMapping("/{id}/delete-lock")
    public UserResponse setDeleteLock(@PathVariable Long id, @Valid @RequestBody DeleteLockRequest req,
                                      @AuthenticationPrincipal Jwt jwt) {
        return userService.setDeleteLocked(id, req.deleteLocked(), currentUserId(jwt));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        userService.delete(id, currentUserId(jwt));
    }

    static Long currentUserId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
