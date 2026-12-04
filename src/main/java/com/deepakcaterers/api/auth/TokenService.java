package com.deepakcaterers.api.auth;

import com.deepakcaterers.api.config.JwtProperties;
import com.deepakcaterers.api.user.AppUser;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Issues signed HS256 access tokens. Subject = user id. */
@Service
public class TokenService {

    static final String CLAIM_NAME = "name";
    static final String CLAIM_USERNAME = "preferred_username";

    private final JwtEncoder encoder;
    private final JwtProperties props;
    private final Clock clock;

    @Autowired
    public TokenService(JwtEncoder encoder, JwtProperties props) {
        this(encoder, props, Clock.systemUTC());
    }

    /** For tests that need a fixed time. */
    TokenService(JwtEncoder encoder, JwtProperties props, Clock clock) {
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
    }

    public LoginResponse issue(AppUser user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(props.expiry());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .subject(String.valueOf(user.getId()))
                .claim(CLAIM_USERNAME, user.getUsername())
                .claim(CLAIM_NAME, user.getDisplayName())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new LoginResponse(token, user.getDisplayName(), expiresAt);
    }
}
