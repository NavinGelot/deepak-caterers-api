package com.deepakcaterers.api.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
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
class InventoryApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    String token;
    long kg, g, litre, tin, bag;

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        String units = body(call(get("/api/v1/units")));
        kg = unit(units, "kg");
        g = unit(units, "g");
        litre = unit(units, "L");
        tin = unit(units, "tin");
        bag = unit(units, "bag");
    }

    @Test
    void unitsAreFixedAndConvert() throws Exception {
        String units = body(call(get("/api/v1/units")));
        assertThat(JsonPath.<List<Boolean>>read(units, "$[?(@.code == 'kg')].base")).containsExactly(true);
        assertThat(JsonPath.<List<Number>>read(units, "$[?(@.code == 'g')].factor").getFirst().doubleValue()).isEqualTo(0.001);
        assertThat(JsonPath.<List<String>>read(units, "$[?(@.code == 'dz')].baseCode")).containsExactly("pc");
        assertThat(JsonPath.<List<String>>read(units, "$[?(@.kind == 'PACK')].code")).contains("tin", "bag", "box");
    }

    @Test
    void seededGroupsAndRawMaterialsAndSearchInAnyLanguage() throws Exception {
        String groups = body(call(get("/api/v1/material-groups")));
        assertThat(JsonPath.<List<String>>read(groups, "$[*].nameEn")).contains("Spices", "Oil & Ghee", "Vegetables");
        String all = body(call(get("/api/v1/products")));
        assertThat(JsonPath.<List<Object>>read(all, "$")).hasSizeGreaterThanOrEqualTo(100);
        assertThat(JsonPath.<List<Number>>read(all, "$[?(@.nameEn == 'Groundnut Oil')].purchaseSize").getFirst().doubleValue()).isEqualTo(15.0);
        for (String q : List.of("besan", "બેસન", "बेसन")) {
            assertThat(JsonPath.<List<String>>read(body(call(get("/api/v1/products").param("q", q))), "$[*].nameEn"))
                    .as(q).containsExactly("Besan (Gram Flour)");
        }
        long spices = ((Number) JsonPath.<List<Object>>read(groups, "$[?(@.nameEn == 'Spices')].id").getFirst()).longValue();
        assertThat(JsonPath.<List<String>>read(body(call(get("/api/v1/products").param("groupId", "" + spices))), "$[*].nameEn"))
                .contains("Turmeric Powder").doesNotContain("Rice");
        // a group with raw materials can only be hidden
        call(delete("/api/v1/material-groups/" + spices)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IN_USE"));
    }

    @Test
    void rawMaterialWithRateHistory() throws Exception {
        String name = "ટેસ્ટ ઘી " + unique();
        String created = body(call(post("/api/v1/products").content("""
            {"nameGu":"%s","nameEn":"Test Ghee","unitId":%d,"purchaseUnitId":%d,"purchaseSize":15,"rate":600,"minStock":30}"""
                .formatted(name, kg, tin))).andExpect(status().isCreated()));
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        assertThat(((Number) JsonPath.read(created, "$.rate")).doubleValue()).isEqualTo(600.0);
        assertThat((String) JsonPath.read(created, "$.rateFrom")).isEqualTo(today.toString());
        assertThat((String) JsonPath.read(created, "$.unitCode")).isEqualTo("kg");

        // new rate from next week → it becomes the current (latest) rate
        String next = today.plusDays(7).toString();
        call(put("/api/v1/products/" + id).content("""
            {"nameGu":"%s","unitId":%d,"purchaseUnitId":%d,"purchaseSize":15,"rate":650,"rateFrom":"%s"}"""
                .formatted(name, kg, tin, next))).andExpect(status().isOk())
                .andExpect(jsonPath("$.rate").value(org.hamcrest.Matchers.closeTo(650.0, 0.001), Double.class)).andExpect(jsonPath("$.rateFrom").value(next));
        // a correction for last month doesn't change the current rate
        call(put("/api/v1/products/" + id).content("""
            {"nameGu":"%s","unitId":%d,"purchaseUnitId":%d,"purchaseSize":15,"rate":580,"rateFrom":"%s"}"""
                .formatted(name, kg, tin, today.minusMonths(1)))).andExpect(status().isOk())
                .andExpect(jsonPath("$.rate").value(org.hamcrest.Matchers.closeTo(650.0, 0.001), Double.class));
        // same rate again adds nothing
        call(put("/api/v1/products/" + id).content("""
            {"nameGu":"%s","unitId":%d,"rate":650}""".formatted(name, kg))).andExpect(status().isOk())
                .andExpect(jsonPath("$.purchaseUnitId").doesNotExist());
        assertThat(JsonPath.<List<Number>>read(body(call(get("/api/v1/products/" + id + "/rates"))), "$[*].rate").stream().map(Number::doubleValue).toList())
                .containsExactly(650.0, 600.0, 580.0);

        call(delete("/api/v1/products/" + id)).andExpect(status().isNoContent());
    }

    @Test
    void rawMaterialChecks() throws Exception {
        String u = unique();
        call(post("/api/v1/products").content("{\"nameGu\":\"X" + u + "\",\"unitId\":" + g + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("NOT_A_BASE_UNIT"));
        call(post("/api/v1/products").content("{\"nameGu\":\"X" + u + "\",\"unitId\":" + kg + ",\"purchaseUnitId\":" + bag + "}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PACK_INCOMPLETE"));
        call(post("/api/v1/products").content("{\"nameGu\":\"X" + u + "\",\"unitId\":" + kg + ",\"purchaseUnitId\":" + litre + ",\"purchaseSize\":5}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("NOT_A_PACK"));
        call(post("/api/v1/products").content("{\"nameGu\":\"X" + u + "\",\"unitId\":" + kg + ",\"rate\":-1}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.rate").exists());
        call(post("/api/v1/products").content("{\"nameGu\":\"બેસન\",\"unitId\":" + kg + "}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NAME_TAKEN"));
        mvc.perform(get("/api/v1/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void suppliers() throws Exception {
        String name = "Shree Traders " + unique();
        String s = body(call(post("/api/v1/suppliers").content("{\"name\":\"" + name + "\",\"mobile\":\"9876543210\",\"address\":\"Deesa\"}"))
                .andExpect(status().isCreated()));
        long id = ((Number) JsonPath.read(s, "$.id")).longValue();
        call(post("/api/v1/suppliers").content("{\"name\":\"" + name.toUpperCase() + "\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("NAME_TAKEN"));
        call(post("/api/v1/suppliers").content("{\"name\":\"Y\",\"mobile\":\"123\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.mobile").exists());

        // a raw material from this supplier → can't delete, only hide
        long p = ((Number) JsonPath.read(body(call(post("/api/v1/products").content(
                "{\"nameGu\":\"સપ્લાયર ટેસ્ટ " + unique() + "\",\"unitId\":" + kg + ",\"supplierId\":" + id + "}"))), "$.id")).longValue();
        assertThat(JsonPath.<List<Integer>>read(body(call(get("/api/v1/suppliers"))), "$[?(@.id == " + id + ")].productCount")).containsExactly(1);
        call(delete("/api/v1/suppliers/" + id)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IN_USE"));
        call(put("/api/v1/suppliers/" + id).content("{\"name\":\"" + name + "\",\"active\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        assertThat(JsonPath.<List<Integer>>read(body(call(get("/api/v1/suppliers").param("activeOnly", "true"))), "$[*].id"))
                .doesNotContain((int) id);
        call(delete("/api/v1/products/" + p)).andExpect(status().isNoContent());
        call(delete("/api/v1/suppliers/" + id)).andExpect(status().isNoContent());
    }

    // ---------------------------------------------------------------- helpers

    private static long unit(String units, String code) {
        return ((Number) JsonPath.<List<Object>>read(units, "$[?(@.code == '" + code + "')].id").getFirst()).longValue();
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
