package com.deepakcaterers.api.auth;

import com.deepakcaterers.api.user.AppUser;
import com.deepakcaterers.api.user.AppUserRepository;
import java.util.Optional;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    /** Hash checked when the user does not exist, so both failures take the same time. */
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-not-a-real-password");
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<AppUser> found = users.findByLogin(request.username());
        String hash = found.map(AppUser::getPasswordHash).orElse(dummyHash);
        boolean passwordOk = passwordEncoder.matches(request.password(), hash);

        AppUser user = found.filter(u -> passwordOk && u.isActive())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
        return tokenService.issue(user);
    }

    @Transactional(readOnly = true)
    public MeResponse me(Long userId) {
        AppUser user = users.findById(userId)
                .filter(AppUser::isActive)
                .orElseThrow(() -> new BadCredentialsException("Account not found or disabled"));
        return new MeResponse(user.getId(), user.getUsername(), user.getDisplayName());
    }
}
