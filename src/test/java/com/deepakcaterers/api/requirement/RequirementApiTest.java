package com.deepakcaterers.api.requirement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.pdf.HtmlToPdf;
import com.deepakcaterers.api.support.PostgresTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Worked example (by hand):
 * <pre>
 * Dish A (100 persons): besan 4 kg +2 %, ghee 3000 g, gas 1 cylinder fixed
 * Dish B (50 persons):  besan 1 kg, salt 100 g
 * Dish C: no recipe
 * Rates: besan 80 (from 2026-01-01), 100 (from 2027-03-01); ghee 600; salt 20; gas none
 *
 * F1 2027-02-14, 250 persons: A, B, C
 *   besan 4×2.5×1.02 + 1×5 = 15.2 kg × 80 = 1216 · ghee 7.5 kg × 600 = 4500 · salt 0.5 kg × 20 = 10 · gas 1
 *   = 5726, per plate 22.90
 * F2 2027-04-01, 100 persons: A, B (as "A / B" choice – both counted)
 *   besan 4.08 + 2 = 6.08 kg × 100 = 608 · ghee 3 kg × 600 = 1800 · salt 0.2 kg × 20 = 4 · gas 1
 *   = 2412, per plate 24.12
 * Order: 8138 for 350 persons = 23.25 per plate; besan 21.28 kg (1824), ghee 10.5 kg = 1 tin (6300),
 *        salt 0.7 kg (14), gas 2 cylinders (no rate)
 * </pre>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RequirementApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    @MockitoBean HtmlToPdf htmlToPdf;
    String token;
    long besan, ghee, salt, gas, orderId, dishC;

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        String units = body(call(get("/api/v1/units")));
        long kg = id(units, "code", "kg"), g = id(units, "code", "g"), cyl = id(units, "code", "cyl"), tin = id(units, "code", "tin");
        String u = UUID.randomUUID().toString().substring(0, 6);
        besan = product("ગણતરી લોટ " + u, "Calc Flour " + u, kg, null, null, "80", "2026-01-01");
        call(put("/api/v1/products/" + besan).content("""
            {"nameGu":"ગણતરી લોટ %s","nameEn":"Calc Flour %s","unitId":%d,"rate":100,"rateFrom":"2027-03-01"}""".formatted(u, u, kg)));
        ghee = product("ગણતરી ચરબી " + u, "Calc Fat " + u, kg, tin, "15", "600", "2026-01-01");
        salt = product("ટેસ્ટ મીઠું " + u, "Test Salt " + u, kg, null, null, "20", "2026-01-01");
        gas = product("ટેસ્ટ ગેસ " + u, "Test Gas " + u, cyl, null, null, null, null);

        long a = dish("વાનગી A " + u), b = dish("વાનગી B " + u);
        dishC = dish("વાનગી C " + u);
        call(put("/api/v1/items/" + a + "/recipe").content("""
            {"batchPersons":100,"notes":"slow fire","lines":[{"productId":%d,"qty":4,"unitId":%d,"wastagePct":2},
             {"productId":%d,"qty":3000,"unitId":%d},{"productId":%d,"qty":1,"unitId":%d,"fixed":true}]}"""
                .formatted(besan, kg, ghee, g, gas, cyl))).andExpect(status().isOk());
        call(put("/api/v1/items/" + b + "/recipe").content("""
            {"batchPersons":50,"lines":[{"productId":%d,"qty":1,"unitId":%d},{"productId":%d,"qty":100,"unitId":%d}]}"""
                .formatted(besan, kg, salt, g))).andExpect(status().isOk());
        orderId = ((Number) JsonPath.read(body(call(post("/api/v1/orders").content("""
            {"partyName":"Calc Test","functions":[
              {"date":"2027-02-14","persons":250,"sections":[{"categoryId":null,"lines":[{"itemId":%d},{"itemId":%d},{"itemId":%d}]}]},
              {"date":"2027-04-01","persons":100,"sections":[{"categoryId":null,"lines":[{"itemId":%d},{"itemId":%d,"choiceWithPrevious":true}]}]}]}"""
                .formatted(a, b, dishC, a, b)))), "$.id")).longValue();
    }

    @Test
    void quantitiesAndCostsAsWorkedOutByHand() throws Exception {
        String r = body(call(get("/api/v1/orders/" + orderId + "/requirements")).andExpect(status().isOk()));
        // function 1
        assertThat(num(r, "$.functions[0].persons")).isEqualTo(250);
        assertThat(qty(r, "functions[0]", besan)).isEqualTo(15.2);
        assertThat(cost(r, "functions[0]", besan)).isEqualTo(1216.0);
        assertThat(rate(r, "functions[0]", besan)).isEqualTo(80.0);   // rate of 14 Feb
        assertThat(qty(r, "functions[0]", ghee)).isEqualTo(7.5);
        assertThat(qty(r, "functions[0]", salt)).isEqualTo(0.5);
        assertThat(qty(r, "functions[0]", gas)).isEqualTo(1.0);       // fixed
        assertThat(num(r, "$.functions[0].cost")).isEqualTo(5726.0);
        assertThat(num(r, "$.functions[0].costPerPlate")).isEqualTo(22.90);
        assertThat(JsonPath.<List<Boolean>>read(r, "$.functions[0].dishes[*].hasRecipe")).containsExactly(true, true, false);
        // function 2: new besan rate, both dishes of the choice counted
        assertThat(qty(r, "functions[1]", besan)).isEqualTo(6.08);
        assertThat(rate(r, "functions[1]", besan)).isEqualTo(100.0);
        assertThat(num(r, "$.functions[1].cost")).isEqualTo(2412.0);
        assertThat(num(r, "$.functions[1].costPerPlate")).isEqualTo(24.12);
        // whole order
        assertThat(num(r, "$.totalPersons")).isEqualTo(350);
        assertThat(num(r, "$.totalCost")).isEqualTo(8138.0);
        assertThat(num(r, "$.costPerPlate")).isEqualTo(23.25);
        assertThat(qty(r, "total", besan)).isEqualTo(21.28);
        assertThat(cost(r, "total", besan)).isEqualTo(1824.0);
        assertThat(qty(r, "total", ghee)).isEqualTo(10.5);
        assertThat(num(r, "$.total[?(@.productId == " + ghee + ")].packs")).isEqualTo(1);
        assertThat(qty(r, "total", gas)).isEqualTo(2.0);
        assertThat(JsonPath.<List<Object>>read(r, "$.total[?(@.productId == " + gas + ")].cost")).containsExactly((Object) null);
        assertThat(JsonPath.<List<Integer>>read(r, "$.dishesWithoutRecipe[*].itemId")).containsExactly((int) dishC);
        assertThat(JsonPath.<List<Integer>>read(r, "$.withoutRate[*].productId")).containsExactly((int) gas);
        call(get("/api/v1/orders/999999/requirements")).andExpect(status().isNotFound());
    }

    @Test
    @SuppressWarnings("unchecked")
    void kitchenSheet() throws Exception {
        when(htmlToPdf.print(any())).thenReturn(blankPdf());
        call(get("/api/v1/orders/" + orderId + "/kitchen-sheet")).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("Kitchen_Calc_Test_14-02-2027_gu.pdf")));
        ArgumentCaptor<Map<String, byte[]>> files = ArgumentCaptor.forClass(Map.class);
        Mockito.verify(htmlToPdf).print(files.capture());
        String html = new String(files.getValue().get("index.html"), StandardCharsets.UTF_8);
        assertThat(html).contains("રસોડા માટે", "તા.14-02-2027", "250 માણસો", "15.2 કિલો", "500 ગ્રામ", "7.5 કિલો",
                "1 ડબ્બો", "slow fire", "રેસિપી નથી", "350 માણસો").doesNotContain("1216", "₹");

        Mockito.reset(htmlToPdf);
        when(htmlToPdf.print(any())).thenReturn(blankPdf());
        call(get("/api/v1/orders/" + orderId + "/kitchen-sheet").param("lang", "en")).andExpect(status().isOk());
        Mockito.verify(htmlToPdf).print(files.capture());
        assertThat(new String(files.getValue().get("index.html"), StandardCharsets.UTF_8))
                .contains("Kitchen sheet", "250 Persons", "15.2 kg", "500 g", "1 tin", "no recipe");
    }

    @Test
    @SuppressWarnings("unchecked")
    void purchaseListWithAndWithoutPrices() throws Exception {
        when(htmlToPdf.print(any())).thenReturn(blankPdf());
        call(get("/api/v1/orders/" + orderId + "/purchase-list")).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("Purchase_Calc_Test_14-02-2027_gu.pdf")));
        ArgumentCaptor<Map<String, byte[]>> files = ArgumentCaptor.forClass(Map.class);
        Mockito.verify(htmlToPdf).print(files.capture());
        String html = new String(files.getValue().get("index.html"), StandardCharsets.UTF_8);
        assertThat(html).contains("ખરીદી યાદી", "14-02-2027 – 01-04-2027 · 350 માણસો", "21.28 કિલો", "10.5 કિલો", "1 ડબ્બો",
                "₹ 1,824", "₹ 6,300", "₹ 8,138", "₹ 100 / કિલો", "\"prices\":true");

        Mockito.reset(htmlToPdf);
        when(htmlToPdf.print(any())).thenReturn(blankPdf());
        call(get("/api/v1/orders/" + orderId + "/purchase-list").param("prices", "false").param("lang", "en")).andExpect(status().isOk());
        Mockito.verify(htmlToPdf).print(files.capture());
        html = new String(files.getValue().get("index.html"), StandardCharsets.UTF_8);
        assertThat(html).contains("Purchase list", "21.28 kg", "1 tin", "\"prices\":false").doesNotContain("₹ 1,824", "₹ 8,138");
    }

    // ---------------------------------------------------------------- helpers

    private long product(String gu, String en, long unit, Long pack, String size, String rate, String from) throws Exception {
        String json = "{\"nameGu\":\"%s\",\"nameEn\":\"%s\",\"unitId\":%d%s%s}".formatted(gu, en, unit,
                pack == null ? "" : ",\"purchaseUnitId\":" + pack + ",\"purchaseSize\":" + size,
                rate == null ? "" : ",\"rate\":" + rate + ",\"rateFrom\":\"" + from + "\"");
        return ((Number) JsonPath.read(body(call(post("/api/v1/products").content(json)).andExpect(status().isCreated())), "$.id")).longValue();
    }

    private long dish(String gu) throws Exception {
        return ((Number) JsonPath.read(body(call(post("/api/v1/items").content("{\"nameGu\":\"" + gu + "\"}"))), "$.id")).longValue();
    }

    private static double num(String json, String path) {
        Object v = JsonPath.read(json, path);
        return ((Number) (v instanceof List<?> l ? l.getFirst() : v)).doubleValue();
    }

    private static double qty(String json, String where, long product) {
        return num(json, "$." + where + (where.equals("total") ? "" : ".materials") + "[?(@.productId == " + product + ")].qty");
    }

    private static double cost(String json, String where, long product) {
        return num(json, "$." + where + (where.equals("total") ? "" : ".materials") + "[?(@.productId == " + product + ")].cost");
    }

    private static double rate(String json, String where, long product) {
        return num(json, "$." + where + ".materials[?(@.productId == " + product + ")].rate");
    }

    static byte[] blankPdf() throws Exception {
        try (PDDocument d = new PDDocument()) {
            d.addPage(new PDPage());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            d.save(out);
            return out.toByteArray();
        }
    }

    private static long id(String json, String field, String value) {
        return ((Number) JsonPath.<List<Object>>read(json, "$[?(@." + field + " == '" + value + "')].id").getFirst()).longValue();
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }
}
