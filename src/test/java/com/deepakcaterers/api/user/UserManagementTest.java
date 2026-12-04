package com.deepakcaterers.api.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserManagementTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;

    /** Token of the bootstrap user "owner" (protected, created on startup). */
    String ownerToken;

    @BeforeEach
    void logInAsOwner() throws Exception {
        ownerToken = token("owner", "owner-pass-123");
    }

    // ---------------------------------------------------------------- list / create

    @Test
    void firstUserIsProtectedAndMarkedAsMe() throws Exception {
        String body = call(get("/api/v1/users"), ownerToken).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Boolean> me = JsonPath.read(body, "$[?(@.username == 'owner')].me");
        List<Boolean> locked = JsonPath.read(body, "$[?(@.username == 'owner')].deleteLocked");
        assertThat(me).containsExactly(true);
        assertThat(locked).containsExactly(true);
    }

    @Test
    void createdUserCanLogIn() throws Exception {
        String u = unique();
        create(u, "Ramesh", null, "ramesh-pass")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value(u))
            .andExpect(jsonPath("$.name").value("Ramesh"))
            .andExpect(jsonPath("$.deleteLocked").value(false))
            .andExpect(jsonPath("$.me").value(false));

        assertThat(token(u, "ramesh-pass")).isNotBlank();
    }

    @Test
    void usernameMustBeUniqueIgnoringCase() throws Exception {
        String u = unique();
        create(u, "A", null, "secret1").andExpect(status().isCreated());
        create(u.toUpperCase(), "B", null, "secret1")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
    }

    @Test
    void mobileMustBeUnique() throws Exception {
        String mobile = uniqueMobile();
        create(unique(), "A", mobile, "secret1").andExpect(status().isCreated());
        create(unique(), "B", mobile, "secret1")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("MOBILE_TAKEN"));
    }

    @Test
    void invalidFieldsAreListed() throws Exception {
        create("x", "", "123", "abc")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION"))
            .andExpect(jsonPath("$.errors.username").exists())
            .andExpect(jsonPath("$.errors.name").exists())
            .andExpect(jsonPath("$.errors.mobile").exists())
            .andExpect(jsonPath("$.errors.password").exists());
    }

    // ---------------------------------------------------------------- edit / passwords

    @Test
    void editChangesNameUsernameAndMobile() throws Exception {
        long id = createId(unique(), "Old", null, "secret1");
        String newUsername = unique();
        String mobile = uniqueMobile();
        call(put("/api/v1/users/" + id).content(json(
                "{\"name\":\"New Name\",\"username\":\"%s\",\"mobile\":\"%s\"}", newUsername, mobile)), ownerToken)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("New Name"))
            .andExpect(jsonPath("$.username").value(newUsername))
            .andExpect(jsonPath("$.mobile").value(mobile));

        assertThat(token(mobile, "secret1")).isNotBlank(); // can log in with the new mobile
    }

    @Test
    void resetPasswordReplacesTheOldOne() throws Exception {
        String u = unique();
        long id = createId(u, "Reset Me", null, "old-pass");
        call(put("/api/v1/users/" + id + "/password").content("{\"newPassword\":\"new-pass\"}"), ownerToken)
            .andExpect(status().isNoContent());

        loginStatus(u, "old-pass").andExpect(status().isUnauthorized());
        loginStatus(u, "new-pass").andExpect(status().isOk());
    }

    @Test
    void changeOwnPasswordNeedsTheCurrentPassword() throws Exception {
        String u = unique();
        createId(u, "Self", null, "first-pass");
        String myToken = token(u, "first-pass");

        call(put("/api/v1/auth/me/password").content("{\"currentPassword\":\"wrong\",\"newPassword\":\"second-pass\"}"), myToken)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("WRONG_CURRENT_PASSWORD"));

        call(put("/api/v1/auth/me/password").content("{\"currentPassword\":\"first-pass\",\"newPassword\":\"second-pass\"}"), myToken)
            .andExpect(status().isNoContent());
        loginStatus(u, "second-pass").andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- protect / delete

    @Test
    void protectedUserCannotBeDeletedUntilUnprotected() throws Exception {
        long id = createId(unique(), "Guarded", null, "secret1");

        call(put("/api/v1/users/" + id + "/delete-lock").content("{\"deleteLocked\":true}"), ownerToken)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deleteLocked").value(true));
        call(delete("/api/v1/users/" + id), ownerToken)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("USER_DELETE_LOCKED"));

        call(put("/api/v1/users/" + id + "/delete-lock").content("{\"deleteLocked\":false}"), ownerToken)
            .andExpect(jsonPath("$.deleteLocked").value(false));
        call(delete("/api/v1/users/" + id), ownerToken).andExpect(status().isNoContent());
    }

    @Test
    void youCannotDeleteYourself() throws Exception {
        String u = unique();
        long id = createId(u, "Me", null, "secret1");
        call(delete("/api/v1/users/" + id), token(u, "secret1"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("CANNOT_DELETE_SELF"));
    }

    @Test
    void deletedUserIsGoneEverywhere() throws Exception {
        String u = unique();
        long id = createId(u, "Leaving", null, "secret1");
        String theirToken = token(u, "secret1");

        call(delete("/api/v1/users/" + id), ownerToken).andExpect(status().isNoContent());

        // cannot log in, token stops working immediately, not listed, can't be found
        loginStatus(u, "secret1").andExpect(status().isUnauthorized());
        call(get("/api/v1/auth/me"), theirToken).andExpect(status().isUnauthorized());
        String list = call(get("/api/v1/users"), ownerToken).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<Object>>read(list, "$[?(@.id == " + id + ")]")).isEmpty();
        call(put("/api/v1/users/" + id + "/password").content("{\"newPassword\":\"whatever\"}"), ownerToken)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        // the username is free again
        create(u, "Someone New", null, "secret2").andExpect(status().isCreated());
    }

    @Test
    void userEndpointsNeedLogin() throws Exception {
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- helpers

    private ResultActions create(String username, String name, String mobile, String password) throws Exception {
        String mobileJson = mobile == null ? "null" : "\"" + mobile + "\"";
        return call(post("/api/v1/users").content(json(
                "{\"name\":\"%s\",\"username\":\"%s\",\"mobile\":%s,\"password\":\"%s\"}",
                name, username, mobileJson, password)), ownerToken);
    }

    private long createId(String username, String name, String mobile, String password) throws Exception {
        String body = create(username, name, mobile, password).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String token(String login, String password) throws Exception {
        String body = loginStatus(login, password).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private ResultActions loginStatus(String login, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json("{\"username\":\"%s\",\"password\":\"%s\"}", login, password)));
    }

    private ResultActions call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
                               String token) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String json(String template, Object... args) {
        return template.formatted(args);
    }

    private static String unique() {
        return "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private static String uniqueMobile() {
        return "9" + String.format("%09d", Math.abs(UUID.randomUUID().getMostSignificantBits() % 1_000_000_000L));
    }
}
