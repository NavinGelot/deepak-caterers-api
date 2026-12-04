package com.deepakcaterers.api.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Categories, function types and times of day share one API shape – every test runs on all three. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LookupApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    String token;

    @BeforeEach
    void logIn() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
    }

    @Test
    void startingDataFromThePdfIsThere() throws Exception {
        String cats = body(call(get("/api/v1/categories")));
        assertThat(JsonPath.<List<String>>read(cats, "$[*].nameGu")).contains("સ્વીટ", "ફરસાણ", "મેન કોર્સ");
        assertThat(JsonPath.<List<String>>read(cats, "$[?(@.nameGu == 'સ્વીટ')].nameEn")).containsExactly("Sweet");
        assertThat(JsonPath.<List<String>>read(cats, "$[?(@.nameGu == 'સ્વીટ')].nameHi")).containsExactly("मिठाई");

        String types = body(call(get("/api/v1/function-types")));
        assertThat(JsonPath.<List<String>>read(types, "$[*].nameGu")).contains("જમણવાર", "રિસેપ્શન", "નાસ્તો");

        String times = body(call(get("/api/v1/times-of-day")));
        assertThat(JsonPath.<List<String>>read(times, "$[*].nameEn"))
                .containsSubsequence("Morning", "Afternoon", "Evening", "Night");
    }

    @ParameterizedTest
    @ValueSource(strings = {"categories", "function-types", "times-of-day"})
    void addEditHideAndDelete(String kind) throws Exception {
        String base = "/api/v1/" + kind;
        String gu = "નવું " + unique();

        String created = body(call(post(base).content(json(gu, "नया", "New", null))).andExpect(status().isCreated()));
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();
        assertThat((Boolean) JsonPath.read(created, "$.active")).isTrue();

        // new entries go to the end of the list
        List<Integer> orders = JsonPath.read(body(call(get(base))), "$[*].sortOrder");
        assertThat(((Number) JsonPath.read(created, "$.sortOrder")).intValue()).isEqualTo(Collections.max(orders));

        call(put(base + "/" + id).content(json(gu + " 2", "", "Edited", false)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nameGu").value(gu + " 2"))
            .andExpect(jsonPath("$.nameHi").doesNotExist())   // blank → no Hindi name
            .andExpect(jsonPath("$.nameEn").value("Edited"))
            .andExpect(jsonPath("$.active").value(false));

        // hidden entries are left out for the Menu Builder, but still listed for Admin
        assertThat(JsonPath.<List<Object>>read(body(call(get(base + "?activeOnly=true"))), "$[?(@.id == " + id + ")]")).isEmpty();
        assertThat(JsonPath.<List<Object>>read(body(call(get(base))), "$[?(@.id == " + id + ")]")).hasSize(1);

        call(delete(base + "/" + id)).andExpect(status().isNoContent());
        call(delete(base + "/" + id)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"categories", "function-types", "times-of-day"})
    void gujaratiNameIsRequiredAndUnique(String kind) throws Exception {
        String base = "/api/v1/" + kind;
        call(post(base).content(json("", "x", "x", null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.nameGu").exists());

        String gu = "Dup " + unique();
        call(post(base).content(json(gu, null, null, null))).andExpect(status().isCreated());
        call(post(base).content(json(gu.toUpperCase(), null, null, null)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("NAME_TAKEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"categories", "function-types", "times-of-day"})
    void reorderSetsTheNewOrder(String kind) throws Exception {
        String base = "/api/v1/" + kind;
        List<Integer> ids = new ArrayList<>(JsonPath.<List<Integer>>read(body(call(get(base))), "$[*].id"));
        Collections.reverse(ids);

        String result = body(call(put(base + "/order").content("{\"ids\":" + ids + "}")).andExpect(status().isOk()));
        assertThat(JsonPath.<List<Integer>>read(result, "$[*].id")).isEqualTo(ids);

        // an incomplete list is refused (someone else added an entry meanwhile)
        call(put(base + "/order").content("{\"ids\":" + ids.subList(1, ids.size()) + "}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("REORDER_MISMATCH"));

        Collections.reverse(ids); // put it back
        call(put(base + "/order").content("{\"ids\":" + ids + "}")).andExpect(status().isOk());
    }

    @Test
    void needsLogin() throws Exception {
        mvc.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- helpers

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }

    private static String json(String gu, String hi, String en, Boolean active) {
        return "{\"nameGu\":%s,\"nameHi\":%s,\"nameEn\":%s,\"active\":%s}"
                .formatted(q(gu), q(hi), q(en), active == null ? "null" : active.toString());
    }

    private static String q(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
