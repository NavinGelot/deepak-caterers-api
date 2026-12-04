package com.deepakcaterers.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import com.deepakcaterers.api.user.AppUser;
import com.deepakcaterers.api.user.AppUserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired PasswordEncoder passwordEncoder;

    @BeforeEach
    void staffUser() {
        // A second, active account that logs in with a mobile number; bootstrap creates "owner".
        AppUser staff = users.findByLogin("staff")
                .orElseGet(() -> new AppUser("staff", "9876543210", "Staff", passwordEncoder.encode("staff-pass-1")));
        staff.setActive(true);
        users.save(staff);
    }

    @Test
    void firstUserIsCreatedFromBootstrapSettings() {
        AppUser owner = users.findByLogin("owner").orElseThrow();
        assertThat(owner.getDisplayName()).isEqualTo("Lalitbhai");
        assertThat(owner.getPasswordHash()).startsWith("$2"); // BCrypt, never plain text
    }

    @Test
    void loginReturnsTokenAndNameThatTheAppExpects() throws Exception {
        mvc.perform(login("owner", "owner-pass-123"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isString())
            .andExpect(jsonPath("$.name").value("Lalitbhai"))
            .andExpect(jsonPath("$.expiresAt").isString());
    }

    @Test
    void usernameIsCaseInsensitive() throws Exception {
        mvc.perform(login("  OWNER ", "owner-pass-123")).andExpect(status().isOk());
    }

    @Test
    void canLogInWithMobileNumber() throws Exception {
        mvc.perform(login("9876543210", "staff-pass-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Staff"));
    }

    @Test
    void wrongPasswordIs401ProblemJson() throws Exception {
        mvc.perform(login("owner", "wrong"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.detail").value("Invalid username or password"));
    }

    @Test
    void unknownUserGetsTheSameAnswerAsWrongPassword() throws Exception {
        mvc.perform(login("nobody", "whatever"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Invalid username or password"));
    }

    @Test
    void disabledAccountCannotLogIn() throws Exception {
        AppUser staff = users.findByLogin("staff").orElseThrow();
        staff.setActive(false);
        users.save(staff);

        mvc.perform(login("staff", "staff-pass-1")).andExpect(status().isUnauthorized());
    }

    @Test
    void blankFieldsAre400() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"\",\"password\":\"\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void tokenOpensProtectedEndpoints() throws Exception {
        String body = mvc.perform(login("owner", "owner-pass-123"))
            .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.token");

        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("owner"))
            .andExpect(jsonPath("$.name").value("Lalitbhai"));
    }

    @Test
    void protectedEndpointWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void forgedTokenIs401() throws Exception {
        String forged = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiaXNzIjoiZGVlcGFrLWNhdGVyZXJzIn0.c2lnbmF0dXJl";
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + forged))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    private static RequestBuilder login(String username, String password) {
        return post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }
}
