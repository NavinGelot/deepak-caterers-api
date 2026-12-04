package com.deepakcaterers.api.order;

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
class OrderApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    String token;
    long sweet, farsan, main, morning, afternoon, breakfast, meal;
    long motichoor, gulabjamun, mohanthal, bhajiya, roti, dal, tea, khakhra, rabdi, basundi;

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        String cats = body(call(get("/api/v1/categories")));
        sweet = idByEn(cats, "Sweet");
        farsan = idByEn(cats, "Farsan");
        main = idByEn(cats, "Main Course");
        String timesJson = body(call(get("/api/v1/times-of-day")));
        morning = idByEn(timesJson, "Morning");
        afternoon = idByEn(timesJson, "Afternoon");
        String types = body(call(get("/api/v1/function-types")));
        breakfast = idByEn(types, "Breakfast");
        meal = idByEn(types, "Meal");
        String dishes = body(call(get("/api/v1/items")));
        motichoor = idByEn(dishes, "Motichoor");
        gulabjamun = idByEn(dishes, "Hot Gulab Jamun");
        mohanthal = idByEn(dishes, "Mohanthal");
        bhajiya = idByEn(dishes, "Mix Bhajiya");
        roti = idByEn(dishes, "Butter Roti-Puri");
        dal = idByEn(dishes, "Gujarati Dal-Rice");
        tea = idByEn(dishes, "Tea-Coffee");
        khakhra = idByEn(dishes, "Khakhra");
        rabdi = idByEn(dishes, "Angoor Rabdi");
        basundi = idByEn(dishes, "Sitafal Basundi");
    }

    /** The first two functions of the sample PDF (Mewada Lalitbhai). */
    private String sampleOrder(String party, String mobile, Integer version) {
        return """
            {"partyName":"%s","locality":"અમી સોસાયટી ડીસા","venue":"રાજપથ પાર્ટી પ્લોટ, ડીસા","mobile":"%s",
             "invocation":"શ્રી ગણેશાય નમઃ","notes":null,"version":%s,
             "functions":[
               {"date":"2027-02-14","timeOfDayId":%d,"functionTypeId":%d,"customTitle":null,"persons":250,
                "sections":[{"categoryId":null,"lines":[
                   {"itemId":%d,"live":false,"choiceWithPrevious":true},
                   {"itemId":%d,"live":false,"choiceWithPrevious":false}]}]},
               {"date":"2027-02-14","timeOfDayId":%d,"functionTypeId":%d,"customTitle":null,"persons":500,
                "sections":[
                  {"categoryId":%d,"lines":[
                     {"itemId":%d,"live":false,"choiceWithPrevious":false},
                     {"itemId":%d,"live":false,"choiceWithPrevious":false},
                     {"itemId":%d,"live":true,"choiceWithPrevious":false},
                     {"itemId":%d,"live":false,"choiceWithPrevious":false},
                     {"itemId":%d,"live":false,"choiceWithPrevious":true}]},
                  {"categoryId":%d,"lines":[{"itemId":%d,"live":false,"choiceWithPrevious":false}]},
                  {"categoryId":%d,"lines":[
                     {"itemId":%d,"live":false,"choiceWithPrevious":false},
                     {"itemId":%d,"live":false,"choiceWithPrevious":false}]}]}
             ]}""".formatted(party, mobile, version == null ? "null" : version,
                morning, breakfast, tea, khakhra,
                afternoon, meal, sweet, motichoor, gulabjamun, mohanthal, rabdi, basundi,
                farsan, bhajiya, main, roti, dal);
    }

    @Test
    void createKeepsTheWholeMenuWithNamesInAllLanguages() throws Exception {
        String r = body(call(post("/api/v1/orders").content(sampleOrder("મેવાડા લલીતભાઈ", "9876500001", null)))
                .andExpect(status().isCreated()));

        assertThat((String) JsonPath.read(r, "$.orderNo")).matches("DC-\\d{4}-\\d{4}");
        assertThat((String) JsonPath.read(r, "$.status")).isEqualTo("DRAFT");
        assertThat(JsonPath.<List<Object>>read(r, "$.functions")).hasSize(2);
        // function heading names copied in 3 languages
        assertThat((String) JsonPath.read(r, "$.functions[1].timeName.gu")).isEqualTo("બપોરે");
        assertThat((String) JsonPath.read(r, "$.functions[1].typeName.en")).isEqualTo("Meal");
        // breakfast: no heading; first line can't be "or previous"
        assertThat((Object) JsonPath.read(r, "$.functions[0].sections[0].name")).isNull();
        assertThat((Boolean) JsonPath.read(r, "$.functions[0].sections[0].lines[0].choiceWithPrevious")).isFalse();
        // sections and lines keep their order
        assertThat(JsonPath.<List<String>>read(r, "$.functions[1].sections[*].name.gu"))
                .containsExactly("સ્વીટ", "ફરસાણ", "મેન કોર્સ");
        assertThat(JsonPath.<List<String>>read(r, "$.functions[1].sections[0].lines[*].name.gu"))
                .containsExactly("મોતિચુર", "ગરમ ગુલાબજાંબુ", "મોહનથાળ", "અંગુર રબડી", "સીતાફળ બાસુંદી");
        assertThat((Boolean) JsonPath.read(r, "$.functions[1].sections[0].lines[2].live")).isTrue();
        assertThat((Boolean) JsonPath.read(r, "$.functions[1].sections[0].lines[4].choiceWithPrevious")).isTrue();
        assertThat((String) JsonPath.read(r, "$.functions[1].sections[0].lines[1].name.hi")).isEqualTo("गरम गुलाब जामुन");
    }

    @Test
    void saveNeedsTheLatestVersion() throws Exception {
        String created = body(call(post("/api/v1/orders").content(sampleOrder("Version Test", "", null))));
        long id = id(created);
        int v = JsonPath.read(created, "$.version");

        String saved = body(call(put("/api/v1/orders/" + id).content(sampleOrder("Version Test 2", "", v)))
                .andExpect(status().isOk()));
        assertThat((Integer) JsonPath.read(saved, "$.version")).isGreaterThan(v);
        assertThat((String) JsonPath.read(saved, "$.partyName")).isEqualTo("Version Test 2");

        // someone still on the old version can't overwrite
        call(put("/api/v1/orders/" + id).content(sampleOrder("Stale", "", v)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("ORDER_CHANGED"));
    }

    @Test
    void renamingADishDoesNotChangeASavedOrder() throws Exception {
        String dishName = "ટેસ્ટ વાનગી " + unique();
        String dish = body(call(post("/api/v1/items").content(
                "{\"nameGu\":\"%s\",\"nameEn\":\"Test\",\"categoryId\":%d,\"live\":false}".formatted(dishName, sweet))));
        long dishId = id(dish);
        String order = body(call(post("/api/v1/orders").content("""
            {"partyName":"Snapshot","functions":[{"date":"2027-03-01","persons":10,
              "sections":[{"categoryId":%d,"lines":[{"itemId":%d}]}]}]}""".formatted(sweet, dishId))));

        call(put("/api/v1/items/" + dishId).content(
                "{\"nameGu\":\"%s બદલેલું\",\"nameEn\":\"Renamed\",\"categoryId\":%d,\"live\":false}".formatted(dishName, sweet)));

        String again = body(call(get("/api/v1/orders/" + id(order))));
        assertThat((String) JsonPath.read(again, "$.functions[0].sections[0].lines[0].name.gu")).isEqualTo(dishName);
        assertThat((String) JsonPath.read(again, "$.functions[0].sections[0].lines[0].name.en")).isEqualTo("Test");
    }

    @Test
    void listShowsDatesPersonsAndCanSearch() throws Exception {
        String party = "Search " + unique();
        String mobile = "98" + String.format("%08d", (int) (Math.random() * 1e8));
        String created = body(call(post("/api/v1/orders").content(sampleOrder(party, mobile, null))));
        String orderNo = JsonPath.read(created, "$.orderNo");

        for (String q : List.of(party.toUpperCase(), mobile, orderNo)) {
            String list = body(call(get("/api/v1/orders").param("q", q)));
            assertThat(JsonPath.<List<String>>read(list, "$[*].orderNo")).as("q=" + q).containsExactly(orderNo);
            assertThat((String) JsonPath.read(list, "$[0].firstDate")).isEqualTo("2027-02-14");
            assertThat((Integer) JsonPath.read(list, "$[0].functionCount")).isEqualTo(2);
            assertThat((Integer) JsonPath.read(list, "$[0].totalPersons")).isEqualTo(750);
        }
    }

    @Test
    void listCanFilterByFunctionDates() throws Exception {
        String party = "Dates " + unique();
        String orderNo = JsonPath.read(body(call(post("/api/v1/orders").content(sampleOrder(party, "", null)))), "$.orderNo");
        // the sample order's functions are on 2027-02-14
        for (String[] range : new String[][] {{"2027-02-14", "2027-02-14"}, {"2027-02-01", null}, {null, "2027-02-20"}}) {
            var req = get("/api/v1/orders").param("q", party);
            if (range[0] != null) req.param("from", range[0]);
            if (range[1] != null) req.param("to", range[1]);
            assertThat(JsonPath.<List<String>>read(body(call(req)), "$[*].orderNo")).as(String.join("..", java.util.Arrays.asList(range))).containsExactly(orderNo);
        }
        for (String[] range : new String[][] {{"2027-02-15", "2027-03-01"}, {"2027-01-01", "2027-02-13"}}) {
            String list = body(call(get("/api/v1/orders").param("q", party).param("from", range[0]).param("to", range[1])));
            assertThat(JsonPath.<List<String>>read(list, "$[*].orderNo")).isEmpty();
        }
    }

    @Test
    void everyFunctionNeedsADish() throws Exception {
        call(post("/api/v1/orders").content("""
            {"partyName":"Empty fn","functions":[
              {"date":"2027-02-01","persons":10,"sections":[{"categoryId":null,"lines":[{"itemId":%d}]}]},
              {"date":"2027-02-02","persons":10,"sections":[{"categoryId":%d,"lines":[]}]}]}""".formatted(tea, sweet)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FUNCTION_NEEDS_DISH"));
    }

    @Test
    void statusFlowAndDeleteRules() throws Exception {
        long id = id(body(call(post("/api/v1/orders").content(sampleOrder("Status " + unique(), "", null)))));

        call(put("/api/v1/orders/" + id + "/status").content("{\"status\":\"CONFIRMED\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMED"));
        String confirmed = body(call(get("/api/v1/orders").param("status", "CONFIRMED")));
        assertThat(JsonPath.<List<Integer>>read(confirmed, "$[*].id")).contains((int) id);

        call(delete("/api/v1/orders/" + id))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ORDER_NOT_DELETABLE"));

        call(put("/api/v1/orders/" + id + "/status").content("{\"status\":\"CANCELLED\"}")).andExpect(status().isOk());
        call(delete("/api/v1/orders/" + id)).andExpect(status().isNoContent());
        call(get("/api/v1/orders/" + id)).andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void duplicateMakesANewDraft() throws Exception {
        String src = body(call(post("/api/v1/orders").content(sampleOrder("Copy " + unique(), "", null))));
        call(put("/api/v1/orders/" + id(src) + "/status").content("{\"status\":\"COMPLETED\"}"));

        String copy = body(call(post("/api/v1/orders/" + id(src) + "/duplicate")).andExpect(status().isCreated()));
        assertThat(id(copy)).isNotEqualTo(id(src));
        assertThat((String) JsonPath.read(copy, "$.orderNo")).isNotEqualTo(JsonPath.read(src, "$.orderNo"));
        assertThat((String) JsonPath.read(copy, "$.status")).isEqualTo("DRAFT");
        assertThat(JsonPath.<List<String>>read(copy, "$.functions[1].sections[0].lines[*].name.gu"))
                .isEqualTo(JsonPath.read(src, "$.functions[1].sections[0].lines[*].name.gu"));
    }

    @Test
    void partyNameLocalityAndVenueInGujaratiAndHindi() throws Exception {
        String party = "Mewada " + unique();
        String created = body(call(post("/api/v1/orders").content("""
            {"partyName":"%s","locality":"Deesa","venue":"Rajpath Party Plot",
             "gu":{"partyName":"મેવાડા લલિતભાઈ","locality":"ડીસા","venue":"રાજપથ પાર્ટી પ્લોટ"},
             "hi":{"partyName":"मेवाड़ा ललितभाई","locality":"डीसा","venue":""},
             "functions":[{"date":"2027-02-01","persons":50,"sections":[{"categoryId":null,"lines":[{"itemId":%d}]}]}]}""".formatted(party, tea)))
                .andExpect(status().isCreated()));
        assertThat((String) JsonPath.read(created, "$.gu.partyName")).isEqualTo("મેવાડા લલિતભાઈ");
        assertThat((String) JsonPath.read(created, "$.gu.venue")).isEqualTo("રાજપથ પાર્ટી પ્લોટ");
        assertThat((String) JsonPath.read(created, "$.hi.locality")).isEqualTo("डीसा");
        assertThat((Object) JsonPath.read(created, "$.hi.venue")).isNull(); // blank → not set

        String copy = body(call(post("/api/v1/orders/" + id(created) + "/duplicate")));
        assertThat((String) JsonPath.read(copy, "$.hi.partyName")).isEqualTo("मेवाड़ा ललितभाई");

        String found = body(call(get("/api/v1/orders").param("q", "મેવાડા લલિતભાઈ")));
        assertThat(JsonPath.<List<String>>read(found, "$[*].partyName")).contains(party);

        // an order saved without them (older screens) simply has none
        String plain = body(call(post("/api/v1/orders").content(sampleOrder("Plain " + unique(), "", null))));
        assertThat((Object) JsonPath.read(plain, "$.gu.partyName")).isNull();
    }

    @Test
    void validationAndUnknownIds() throws Exception {
        call(post("/api/v1/orders").content("""
            {"partyName":"","functions":[{"date":null,"persons":0,"sections":[]}]}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.partyName").exists())
            .andExpect(jsonPath("$.errors['functions[0].date']").exists())
            .andExpect(jsonPath("$.errors['functions[0].persons']").exists());

        call(post("/api/v1/orders").content("""
            {"partyName":"X","functions":[{"date":"2027-01-01","persons":5,
              "sections":[{"categoryId":null,"lines":[{"itemId":999999}]}]}]}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
    }

    @Test
    void masterDataUsedOnAnOrderCanOnlyBeHidden() throws Exception {
        // a fresh category, occasion, time and dish, used on one order
        long cat = id(body(call(post("/api/v1/categories").content("{\"nameGu\":\"કેટ " + unique() + "\"}"))));
        long type = id(body(call(post("/api/v1/function-types").content("{\"nameGu\":\"પ્રસંગ " + unique() + "\"}"))));
        long time = id(body(call(post("/api/v1/times-of-day").content("{\"nameGu\":\"સમય " + unique() + "\"}"))));
        long dish = id(body(call(post("/api/v1/items").content("{\"nameGu\":\"વાનગી " + unique() + "\",\"live\":false}"))));
        call(post("/api/v1/orders").content("""
            {"partyName":"In use","functions":[{"date":"2027-01-01","persons":5,"timeOfDayId":%d,"functionTypeId":%d,
              "sections":[{"categoryId":%d,"lines":[{"itemId":%d}]}]}]}""".formatted(time, type, cat, dish)))
            .andExpect(status().isCreated());

        for (String path : List.of("/api/v1/items/" + dish, "/api/v1/categories/" + cat,
                "/api/v1/function-types/" + type, "/api/v1/times-of-day/" + time)) {
            call(delete(path)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IN_USE"));
        }
    }

    @Test
    void needsLogin() throws Exception {
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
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
