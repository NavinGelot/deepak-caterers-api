package com.deepakcaterers.api.template;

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
class TemplateApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    String token;
    long sweet, farsan, meal, afternoon, motichoor, mohanthal, bhajiya, dal;

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        String cats = body(call(get("/api/v1/categories")));
        sweet = idByEn(cats, "Sweet");
        farsan = idByEn(cats, "Farsan");
        meal = idByEn(body(call(get("/api/v1/function-types"))), "Meal");
        afternoon = idByEn(body(call(get("/api/v1/times-of-day"))), "Afternoon");
        String dishes = body(call(get("/api/v1/items")));
        motichoor = idByEn(dishes, "Motichoor");
        mohanthal = idByEn(dishes, "Mohanthal");
        bhajiya = idByEn(dishes, "Mix Bhajiya");
        dal = idByEn(dishes, "Gujarati Dal-Rice");
    }

    private String lunch(String name) {
        return """
            {"name":"%s","functionTypeId":%d,"timeOfDayId":%d,"sections":[
              {"categoryId":%d,"lines":[{"itemId":%d},{"itemId":%d,"choiceWithPrevious":true}]},
              {"categoryId":%d,"lines":[{"itemId":%d,"live":true,"note":"hot"}]},
              {"categoryId":null,"lines":[{"itemId":%d,"choiceWithPrevious":true}]}]}"""
                .formatted(name, meal, afternoon, sweet, motichoor, mohanthal, farsan, bhajiya, dal);
    }

    @Test
    void createReadUpdateDelete() throws Exception {
        String name = "Gujarati Lunch " + unique();
        String created = body(call(post("/api/v1/templates").content(lunch(name))).andExpect(status().isCreated()));
        long id = id(created);
        assertThat((Integer) JsonPath.read(created, "$.dishCount")).isEqualTo(4);
        assertThat((Integer) JsonPath.read(created, "$.functionTypeId")).isEqualTo((int) meal);
        assertThat(JsonPath.<List<Boolean>>read(created, "$.sections[0].lines[*].choiceWithPrevious")).containsExactly(false, true);
        assertThat((Boolean) JsonPath.read(created, "$.sections[1].lines[0].live")).isTrue();
        assertThat((String) JsonPath.read(created, "$.sections[1].lines[0].note")).isEqualTo("hot");
        // first dish of a section can't be "or previous"
        assertThat((Boolean) JsonPath.read(created, "$.sections[2].lines[0].choiceWithPrevious")).isFalse();
        assertThat((Boolean) JsonPath.read(created, "$.active")).isTrue();

        call(put("/api/v1/templates/" + id).content("""
            {"name":"%s","active":false,"sections":[{"categoryId":null,"lines":[{"itemId":%d}]}]}""".formatted(name, dal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dishCount").value(1))
                .andExpect(jsonPath("$.functionTypeId").doesNotExist());

        assertThat(JsonPath.<List<Integer>>read(body(call(get("/api/v1/templates").param("activeOnly", "true"))), "$[*].id"))
                .doesNotContain((int) id);
        assertThat(JsonPath.<List<Integer>>read(body(call(get("/api/v1/templates"))), "$[*].id")).contains((int) id);

        call(delete("/api/v1/templates/" + id)).andExpect(status().isNoContent());
        call(get("/api/v1/templates/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEMPLATE_NOT_FOUND"));
    }

    @Test
    void namesAreUniqueIgnoringCase() throws Exception {
        String name = "Snacks " + unique();
        call(post("/api/v1/templates").content(lunch(name))).andExpect(status().isCreated());
        call(post("/api/v1/templates").content(lunch(name.toUpperCase())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NAME_TAKEN"));
    }

    @Test
    void reorder() throws Exception {
        long a = id(body(call(post("/api/v1/templates").content(lunch("A " + unique())))));
        long b = id(body(call(post("/api/v1/templates").content(lunch("B " + unique())))));
        List<Integer> all = JsonPath.read(body(call(get("/api/v1/templates"))), "$[*].id");
        List<Integer> wanted = new java.util.ArrayList<>(all);
        wanted.remove(Integer.valueOf((int) b));
        wanted.add(wanted.indexOf((int) a), (int) b);
        String res = body(call(put("/api/v1/templates/order").content("{\"ids\":" + wanted + "}")).andExpect(status().isOk()));
        assertThat(JsonPath.<List<Integer>>read(res, "$[*].id")).isEqualTo(wanted);
        call(put("/api/v1/templates/order").content("{\"ids\":[" + a + "]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REORDER_MISMATCH"));
    }

    @Test
    void dishesUsedInATemplateCanOnlyBeHidden() throws Exception {
        String dish = body(call(post("/api/v1/items").content(
                "{\"nameGu\":\"ટેમ્પલેટ વાનગી " + unique() + "\",\"categoryId\":null,\"live\":false,\"active\":true}"))
                .andExpect(status().isCreated()));
        long dishId = id(dish);
        long t = id(body(call(post("/api/v1/templates").content("""
            {"name":"Uses dish %s","sections":[{"categoryId":null,"lines":[{"itemId":%d}]}]}""".formatted(unique(), dishId)))));
        call(delete("/api/v1/items/" + dishId)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IN_USE"));
        call(delete("/api/v1/function-types/" + meal)).andExpect(status().isConflict());
        call(delete("/api/v1/templates/" + t)).andExpect(status().isNoContent());
        call(delete("/api/v1/items/" + dishId)).andExpect(status().isNoContent());
    }

    @Test
    void validation() throws Exception {
        call(post("/api/v1/templates").content("{\"name\":\"\",\"sections\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.sections").exists());
        call(post("/api/v1/templates").content("{\"name\":\"X" + unique() + "\",\"sections\":[{\"lines\":[{\"itemId\":999999}]}]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
        call(post("/api/v1/templates").content("{\"name\":\"X" + unique() + "\",\"functionTypeId\":999999,\"sections\":[]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("FUNCTION_TYPE_NOT_FOUND"));
        mvc.perform(get("/api/v1/templates")).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- helpers

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private static long idByEn(String json, String en) {
        List<Object> ids = JsonPath.read(json, "$[?(@.nameEn == '" + en + "')].id");
        assertThat(ids).as(en).hasSize(1);
        return ((Number) ids.get(0)).longValue();
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
