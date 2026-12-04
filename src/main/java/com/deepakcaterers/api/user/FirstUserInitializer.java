package com.deepakcaterers.api.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * There is no sign-up screen. On the very first start (empty users table) this creates
 * one login from APP_ADMIN_USERNAME / APP_ADMIN_PASSWORD. After that it does nothing.
 */
@Component
class FirstUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstUserInitializer.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final BootstrapProperties props;

    FirstUserInitializer(AppUserRepository users, PasswordEncoder passwordEncoder, BootstrapProperties props) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.props = props;
    }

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
        users.save(new AppUser(props.username(), null, name, passwordEncoder.encode(props.password())));
        log.info("Created first login '{}'.", AppUser.normalizeUsername(props.username()));
    }
}
