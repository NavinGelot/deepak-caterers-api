package com.deepakcaterers.api.inquiry;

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
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The landing page's form (no login) and the Inquiries page (login). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InquiryApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    String token;
    /** Every test is its own visitor, so tests don't use up each other's limit. */
    final String address = UUID.randomUUID().toString();

    @BeforeEach
    void logIn() throws Exception {
        token = JsonPath.read(body(mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))), "$.token");
    }

    @Test
    void visitorSendsAnInquiryAndTheOwnerHandlesIt() throws Exception {
        String name = "Visitor " + UUID.randomUUID();
        long meal = functionType("નામ " + UUID.randomUUID(), true);
        int before = newCount();

        submit("  " + name + " ", "+91 98765 43210", meal).andExpect(status().isNoContent());

        Map<String, Object> saved = byName(name);
        assertThat(saved).containsEntry("mobile", "9876543210").containsEntry("status", "NEW")
                .containsEntry("typeEn", "Test type");
        assertThat(newCount()).isEqualTo(before + 1);

        String url = "/api/v1/inquiries/" + saved.get("id");
        // deleting the function type keeps the inquiry and what it was for
        call(delete("/api/v1/function-types/" + meal)).andExpect(status().isNoContent());
        assertThat(byName(name)).containsEntry("typeEn", "Test type");

        call(put(url + "/status").content("{\"status\":\"CALLED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CALLED"));
        assertThat(newCount()).isEqualTo(before);
        String onlyNew = body(call(get("/api/v1/inquiries?status=NEW")));
        assertThat(JsonPath.<List<Object>>read(onlyNew, "$[?(@.id == " + saved.get("id") + ")]")).isEmpty();

        call(delete(url)).andExpect(status().isNoContent());
        call(delete(url)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void nameAndOccasionAreOptionalAndAnUnknownOccasionIsIgnored() throws Exception {
        submit(null, "9727092100", null).andExpect(status().isNoContent());
        String name = "Unknown type " + UUID.randomUUID();
        submit(name, "9727092100", 999_999L).andExpect(status().isNoContent());
        assertThat(byName(name).get("typeGu")).isNull();
    }

    @ParameterizedTest
    @CsvSource({"9876543210", "09876543210", "+91-98765-43210", "૯૮૭૬૫૪૩૨૧૦", "९८७६५४३२१०"})
    void mobileIsStoredAsTenDigits(String typed) {
        assertThat(InquiryService.normalizeMobile(typed)).isEqualTo("9876543210");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "1234567890", "98765432101", "abcdefghij"})
    void wrongMobileIsRefused(String typed) throws Exception {
        submit("X", typed, null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_MOBILE"));
    }

    @Test
    void missingMobileIsAValidationError() throws Exception {
        submit("X", "", null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.mobile").exists());
    }

    @Test
    void publicListHasOnlyVisibleTypesAndOnlyNames() throws Exception {
        long shown = functionType("દેખાય " + UUID.randomUUID(), true);
        long hidden = functionType("છુપાયેલ " + UUID.randomUUID(), false);
        String list = body(mvc.perform(get("/api/v1/public/function-types")).andExpect(status().isOk()));
        assertThat(JsonPath.<List<Integer>>read(list, "$[*].id")).contains((int) shown).doesNotContain((int) hidden);
        assertThat(JsonPath.<Map<String, Object>>read(list, "$[0]")).containsOnlyKeys("id", "nameGu", "nameHi", "nameEn");
    }

    @Test
    void tooManyFromOneAddressAreRefusedButOthersStillGetThrough() throws Exception {
        for (int i = 0; i < InquiryLimiter.PER_ADDRESS_AND_HOUR; i++) {
            submit(null, "9876543210", null).andExpect(status().isNoContent());
        }
        submit(null, "9876543210", null).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_INQUIRIES"));
        submitFrom("another-" + address, null, "9876543210", null).andExpect(status().isNoContent());
    }

    @Test
    void readingInquiriesNeedsLogin() throws Exception {
        mvc.perform(get("/api/v1/inquiries")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/inquiries/new-count")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/public/inquiries")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/function-types")).andExpect(status().isUnauthorized());
    }

    // --- helpers ---

    private ResultActions submit(String name, String mobile, Long typeId) throws Exception {
        return submitFrom(address, name, mobile, typeId);
    }

    private ResultActions submitFrom(String from, String name, String mobile, Long typeId) throws Exception {
        String json = "{\"name\":%s,\"mobile\":\"%s\",\"functionTypeId\":%s}"
                .formatted(name == null ? "null" : "\"" + name + "\"", mobile, typeId);
        return mvc.perform(post("/api/v1/public/inquiries").with(r -> {
            r.setRemoteAddr(from);
            return r;
        }).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long functionType(String gu, boolean active) throws Exception {
        String json = "{\"nameGu\":\"%s\",\"nameHi\":\"\",\"nameEn\":\"Test type\",\"active\":%s}".formatted(gu, active);
        return ((Number) JsonPath.read(body(call(post("/api/v1/function-types").content(json))), "$.id")).longValue();
    }

    private Map<String, Object> byName(String name) throws Exception {
        List<Map<String, Object>> hits = JsonPath.read(body(call(get("/api/v1/inquiries"))), "$[?(@.name == '" + name + "')]");
        assertThat(hits).hasSize(1);
        return hits.getFirst();
    }

    private int newCount() throws Exception {
        return JsonPath.read(body(call(get("/api/v1/inquiries/new-count"))), "$.count");
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }
}
