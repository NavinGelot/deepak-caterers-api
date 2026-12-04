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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ItemApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    String token;
    long sweetId;
    long farsanId;

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        String cats = body(call(get("/api/v1/categories")));
        sweetId = ((Number) JsonPath.<List<Object>>read(cats, "$[?(@.nameEn == 'Sweet')].id").get(0)).longValue();
        farsanId = ((Number) JsonPath.<List<Object>>read(cats, "$[?(@.nameEn == 'Farsan')].id").get(0)).longValue();
    }

    @Test
    void dishesFromThePdfArePreFilledWithCategoryAndLiveTag() throws Exception {
        String all = body(call(get("/api/v1/items")));
        assertThat(JsonPath.<List<Object>>read(all, "$[*]").size()).isGreaterThanOrEqualTo(98);

        // મોહનથાળ: Sweet, printed as "લાઈવ મોહનથાળ" → stored once with live = true
        assertThat(JsonPath.<List<Object>>read(all, "$[?(@.nameGu == 'મોહનથાળ')].categoryId"))
                .containsExactly((int) sweetId);
        assertThat(JsonPath.<List<Boolean>>read(all, "$[?(@.nameGu == 'મોહનથાળ')].live")).containsExactly(true);
        assertThat(JsonPath.<List<String>>read(all, "$[?(@.nameGu == 'ગરમ ગુલાબજાંબુ')].nameHi"))
                .containsExactly("गरम गुलाब जामुन");
        // breakfast items have no category
        assertThat(JsonPath.<List<Object>>read(all, "$[?(@.nameGu == 'ચા-કોફી')].categoryId")).containsExactly((Object) null);
    }

    @Test
    void listIsInMenuOrderWithUncategorizedLast() throws Exception {
        String all = body(call(get("/api/v1/items")));
        List<Object> cats = JsonPath.read(all, "$[*].categoryId");
        // once a dish without category appears, only dishes without category follow
        int firstNull = cats.indexOf(null);
        assertThat(firstNull).isPositive();
        assertThat(cats.subList(firstNull, cats.size())).containsOnlyNulls();
    }

    @Test
    void searchWorksInAllThreeLanguages() throws Exception {
        for (String q : List.of("શીરો", "हलवा", "sheera", "SHEERA")) {
            String r = body(call(get("/api/v1/items").param("q", q)));
            assertThat(JsonPath.<List<String>>read(r, "$[*].nameGu")).as("q=" + q).contains("મગની દાળનો શીરો");
        }
    }

    @Test
    void filterByCategoryOrUncategorized() throws Exception {
        String sweets = body(call(get("/api/v1/items?categoryId=" + sweetId)));
        assertThat(JsonPath.<List<Integer>>read(sweets, "$[*].categoryId")).isNotEmpty().containsOnly((int) sweetId);

        String none = body(call(get("/api/v1/items?uncategorized=true")));
        assertThat(JsonPath.<List<String>>read(none, "$[*].nameGu")).contains("ચા-કોફી", "ખાખરા");
        assertThat(JsonPath.<List<Object>>read(none, "$[*].categoryId")).containsOnlyNulls();
    }

    @Test
    void addEditHideDelete() throws Exception {
        String gu = "નવી વાનગી " + unique();
        String created = body(call(post("/api/v1/items").content(json(gu, "", "New Dish", sweetId, true, null)))
                .andExpect(status().isCreated()));
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();
        assertThat((Boolean) JsonPath.read(created, "$.live")).isTrue();
        assertThat((Object) JsonPath.read(created, "$.nameHi")).isNull();

        call(put("/api/v1/items/" + id).content(json(gu, "नई डिश", "New Dish", farsanId, false, false)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.categoryId").value(farsanId))
            .andExpect(jsonPath("$.live").value(false))
            .andExpect(jsonPath("$.active").value(false))
            .andExpect(jsonPath("$.nameHi").value("नई डिश"));

        String active = body(call(get("/api/v1/items?activeOnly=true")));
        assertThat(JsonPath.<List<Object>>read(active, "$[?(@.id == " + id + ")]")).isEmpty();

        call(delete("/api/v1/items/" + id)).andExpect(status().isNoContent());
        call(delete("/api/v1/items/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void dishWithoutCategoryIsAllowed() throws Exception {
        call(post("/api/v1/items").content(json("વાનગી " + unique(), null, null, null, false, null)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.categoryId").doesNotExist());
    }

    @Test
    void validation() throws Exception {
        call(post("/api/v1/items").content(json("", null, null, null, false, null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.nameGu").exists());
        call(post("/api/v1/items").content(json("મોહનથાળ", null, null, sweetId, false, null)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("NAME_TAKEN"));
        call(post("/api/v1/items").content(json("x " + unique(), null, null, 999999L, false, null)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void categoryUsedByDishesCannotBeDeleted() throws Exception {
        call(delete("/api/v1/categories/" + sweetId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("IN_USE"));
    }

    // ---------------------------------------------------------------- helpers

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }

    private static String json(String gu, String hi, String en, Long categoryId, boolean live, Boolean active) {
        return "{\"nameGu\":%s,\"nameHi\":%s,\"nameEn\":%s,\"categoryId\":%s,\"live\":%s,\"active\":%s}".formatted(
                q(gu), q(hi), q(en), categoryId == null ? "null" : categoryId, live, active == null ? "null" : active);
    }

    private static String q(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
