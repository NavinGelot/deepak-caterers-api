package com.deepakcaterers.api.recipe;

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
class RecipeApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    String token;
    long kg, g, litre, ml, pc, cyl, besan, ghee, sugar, milk, gas, dish;

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        String units = body(call(get("/api/v1/units")));
        kg = id(units, "code", "kg");
        g = id(units, "code", "g");
        litre = id(units, "code", "L");
        ml = id(units, "code", "ml");
        pc = id(units, "code", "pc");
        cyl = id(units, "code", "cyl");
        String products = body(call(get("/api/v1/products")));
        besan = id(products, "nameEn", "Besan (Gram Flour)");
        ghee = id(products, "nameEn", "Pure Ghee");
        sugar = id(products, "nameEn", "Sugar");
        milk = id(products, "nameEn", "Milk");
        gas = id(products, "nameEn", "Gas Cylinder (19 kg)");
        // a fresh dish per test
        dish = ((Number) JsonPath.read(body(call(post("/api/v1/items").content(
                "{\"nameGu\":\"રેસિપી ટેસ્ટ " + UUID.randomUUID().toString().substring(0, 8) + "\"}"))), "$.id")).longValue();
    }

    private String mohanthal() {
        return """
            {"batchPersons":100,"notes":"Roast besan slowly","lines":[
              {"productId":%d,"qty":4,"unitId":%d,"wastagePct":2},
              {"productId":%d,"qty":3000,"unitId":%d},
              {"productId":%d,"qty":4,"unitId":%d},
              {"productId":%d,"qty":500,"unitId":%d},
              {"productId":%d,"qty":1,"unitId":%d,"fixed":true}]}"""
                .formatted(besan, kg, ghee, g, sugar, kg, milk, ml, gas, cyl);
    }

    @Test
    void noRecipeYetThenSaveAndRead() throws Exception {
        call(get("/api/v1/items/" + dish + "/recipe")).andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(false)).andExpect(jsonPath("$.batchPersons").value(100))
                .andExpect(jsonPath("$.lines").isEmpty());

        call(put("/api/v1/items/" + dish + "/recipe").content(mohanthal())).andExpect(status().isOk());
        String r = body(call(get("/api/v1/items/" + dish + "/recipe")));
        assertThat((Boolean) JsonPath.read(r, "$.exists")).isTrue();
        assertThat((String) JsonPath.read(r, "$.notes")).isEqualTo("Roast besan slowly");
        assertThat(JsonPath.<List<Integer>>read(r, "$.lines[*].productId"))
                .containsExactly((int) besan, (int) ghee, (int) sugar, (int) milk, (int) gas);
        assertThat((Integer) JsonPath.read(r, "$.lines[1].unitId")).isEqualTo((int) g);
        assertThat(((Number) JsonPath.read(r, "$.lines[0].wastagePct")).doubleValue()).isEqualTo(2.0);
        assertThat((Boolean) JsonPath.read(r, "$.lines[4].fixed")).isTrue();
        assertThat((Boolean) JsonPath.read(r, "$.lines[0].fixed")).isFalse();

        assertThat(JsonPath.<List<Integer>>read(body(call(get("/api/v1/recipes"))), "$[?(@.itemId == " + dish + ")].lineCount"))
                .containsExactly(5);

        // other batch size, fewer lines
        call(put("/api/v1/items/" + dish + "/recipe").content("""
            {"batchPersons":50,"lines":[{"productId":%d,"qty":2,"unitId":%d}]}""".formatted(besan, kg)))
                .andExpect(jsonPath("$.batchPersons").value(50)).andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.notes").doesNotExist());
    }

    @Test
    void rawMaterialInARecipeCanOnlyBeHiddenAndEmptyRecipeIsRemoved() throws Exception {
        long p = ((Number) JsonPath.read(body(call(post("/api/v1/products").content(
                "{\"nameGu\":\"રેસિપી માલ " + UUID.randomUUID().toString().substring(0, 8) + "\",\"unitId\":" + kg + "}"))), "$.id")).longValue();
        call(put("/api/v1/items/" + dish + "/recipe").content("""
            {"batchPersons":100,"lines":[{"productId":%d,"qty":1,"unitId":%d}]}""".formatted(p, g))).andExpect(status().isOk());
        call(delete("/api/v1/products/" + p)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IN_USE"));

        call(put("/api/v1/items/" + dish + "/recipe").content("{\"batchPersons\":100,\"lines\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.exists").value(false));
        assertThat(JsonPath.<List<Integer>>read(body(call(get("/api/v1/recipes"))), "$[*].itemId")).doesNotContain((int) dish);
        call(delete("/api/v1/products/" + p)).andExpect(status().isNoContent());
    }

    @Test
    void deletingTheDishDeletesItsRecipe() throws Exception {
        call(put("/api/v1/items/" + dish + "/recipe").content(mohanthal())).andExpect(status().isOk());
        call(delete("/api/v1/items/" + dish)).andExpect(status().isNoContent());
        call(get("/api/v1/items/" + dish + "/recipe")).andExpect(status().isNotFound());
    }

    @Test
    void checks() throws Exception {
        String url = "/api/v1/items/" + dish + "/recipe";
        call(put(url).content("{\"batchPersons\":100,\"lines\":[{\"productId\":%d,\"qty\":1,\"unitId\":%d}]}".formatted(besan, litre)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UNIT_DOES_NOT_FIT"));
        call(put(url).content("{\"batchPersons\":100,\"lines\":[{\"productId\":%d,\"qty\":1,\"unitId\":%d}]}".formatted(besan, pc)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("UNIT_DOES_NOT_FIT"));
        call(put(url).content("{\"batchPersons\":100,\"lines\":[{\"productId\":%d,\"qty\":1,\"unitId\":%d},{\"productId\":%d,\"qty\":2,\"unitId\":%d}]}"
                .formatted(besan, kg, besan, g)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DUPLICATE_PRODUCT"));
        call(put(url).content("{\"batchPersons\":100,\"lines\":[{\"productId\":999999,\"qty\":1,\"unitId\":%d}]}".formatted(kg)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));
        call(put(url).content("{\"batchPersons\":0,\"lines\":[{\"productId\":%d,\"qty\":0,\"unitId\":%d,\"wastagePct\":120}]}".formatted(besan, kg)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.batchPersons").exists());
        call(get("/api/v1/items/999999/recipe")).andExpect(status().isNotFound());
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    private static long id(String json, String field, String value) {
        List<Object> ids = JsonPath.read(json, "$[?(@." + field + " == '" + value + "')].id");
        assertThat(ids).as(value).hasSize(1);
        return ((Number) ids.getFirst()).longValue();
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }
}
