package com.deepakcaterers.api.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * There is no sign-up screen. On the very first start (empty users table) this creates
 * one login from APP_ADMIN_USERNAME / APP_ADMIN_PASSWORD. After that it does nothing.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class FirstUserInitializer implements ApplicationRunner {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final BootstrapProperties props;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        if (!props.isConfigured()) {
            log.warn("No users exist and APP_ADMIN_USERNAME / APP_ADMIN_PASSWORD are not set – nobody can log in.");
            return;
        }
        String name = props.name() == null || props.name().isBlank() ? "Admin" : props.name();
        AppUser first = new AppUser(props.username(), null, name, passwordEncoder.encode(props.password()));
        first.setDeleteLocked(true); // the first account is protected so it can't be deleted by accident
        users.save(first);
        log.info("Created first login '{}'.", AppUser.normalizeUsername(props.username()));
    }
}
