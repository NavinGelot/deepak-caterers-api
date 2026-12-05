package com.deepakcaterers.api.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.report.ReportDtos.Dashboard;
import com.deepakcaterers.api.report.ReportDtos.Month;
import com.deepakcaterers.api.support.PostgresTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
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

/** The test database is shared, so the numbers are checked as "what changed" after adding orders. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    @Autowired ReportService service;
    String token;

    @BeforeEach
    void login() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
    }

    @Test
    void dashboardNumbers() throws Exception {
        int year = ThreadLocalRandom.current().nextInt(2050, 2100);
        LocalDate today = LocalDate.of(year, 3, 10);
        Dashboard before = service.dashboard(today, null);

        String u = UUID.randomUUID().toString().substring(0, 6);
        long dal = dish("રિપોર્ટ દાળ " + u), rice = dish("રિપોર્ટ ભાત " + u), sweet = dish("રિપોર્ટ મીઠાઈ " + u);
        // confirmed: 12 Mar (200) + 20 Apr (150); dal twice in the first function counts once
        long confirmed = order("Report Confirmed " + u, """
            {"date":"%d-03-12","persons":200,"lines":[%d,%d,%d]},{"date":"%d-04-20","persons":150,"lines":[%d,%d]}"""
                .formatted(year, dal, rice, dal, year, dal, sweet));
        call(put("/api/v1/orders/" + confirmed + "/status").content("{\"status\":\"CONFIRMED\"}")).andExpect(status().isOk());
        // draft: 25 Mar (100) – in 30 days, not in 7
        order("Report Draft " + u, """
            {"date":"%d-03-25","persons":100,"lines":[%d]}""".formatted(year, dal));
        // cancelled: never counted
        long cancelled = order("Report Cancelled " + u, """
            {"date":"%d-03-11","persons":999,"lines":[%d,%d,%d]}""".formatted(year, sweet, rice, dal));
        call(put("/api/v1/orders/" + cancelled + "/status").content("{\"status\":\"CANCELLED\"}")).andExpect(status().isOk());
        // already over (before "today"): counted in the month, not in upcoming
        order("Report Past " + u, """
            {"date":"%d-03-01","persons":50,"lines":[%d]}""".formatted(year, rice));

        Dashboard after = service.dashboard(today, null);
        assertThat(after.year()).isEqualTo(year);
        assertThat(after.years()).contains(year);
        var c0 = before.cards();
        var c1 = after.cards();
        assertThat(c1.functionsNext7() - c0.functionsNext7()).isEqualTo(1);
        assertThat(c1.personsNext7() - c0.personsNext7()).isEqualTo(200);
        assertThat(c1.functionsNext30() - c0.functionsNext30()).isEqualTo(2);
        assertThat(c1.personsNext30() - c0.personsNext30()).isEqualTo(300);
        assertThat(c1.waiting() - c0.waiting()).isEqualTo(1);
        assertThat(c1.confirmed() - c0.confirmed()).isEqualTo(1);
        assertThat(after.upcoming()).filteredOn(f -> f.partyName().endsWith(u))
                .extracting(f -> f.partyName().replace(" " + u, "") + " " + f.date().getDayOfMonth() + " " + f.persons())
                .containsExactly("Report Confirmed 12 200", "Report Draft 25 100");

        assertThat(delta(before, after, 3)).isEqualTo(new Month(3, 3, 3, 350));
        assertThat(delta(before, after, 4)).isEqualTo(new Month(4, 1, 1, 150));
        assertThat(delta(before, after, 5)).isEqualTo(new Month(5, 0, 0, 0));

        // dal: 3 functions (450 persons), rice: 2 (250), sweet: 1 (150)
        assertThat(after.topDishes()).filteredOn(d -> d.name().gu().endsWith(u))
                .extracting(d -> d.name().gu().replace(" " + u, "") + " " + d.times() + " " + d.persons())
                .containsExactly("રિપોર્ટ દાળ 3 450", "રિપોર્ટ ભાત 2 250", "રિપોર્ટ મીઠાઈ 1 150");
    }

    @Test
    void endpoint() throws Exception {
        int thisYear = LocalDate.now(ZoneId.of("Asia/Kolkata")).getYear();
        call(get("/api/v1/reports/dashboard")).andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(thisYear))
                .andExpect(jsonPath("$.months.length()").value(12))
                .andExpect(jsonPath("$.cards.functionsNext7").isNumber());
        call(get("/api/v1/reports/dashboard").param("year", "2027")).andExpect(jsonPath("$.year").value(2027));
        call(get("/api/v1/reports/dashboard").param("year", "1999")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_YEAR"));
        mvc.perform(get("/api/v1/reports/dashboard")).andExpect(status().isUnauthorized());
    }

    private static Month delta(Dashboard before, Dashboard after, int month) {
        Month a = before.months().get(month - 1), b = after.months().get(month - 1);
        return new Month(month, b.orders() - a.orders(), b.functions() - a.functions(), b.persons() - a.persons());
    }

    /** functions: {"date":..,"persons":..,"lines":[itemIds]} */
    private long order(String party, String functions) throws Exception {
        String fns = functions.replaceAll("\"lines\":\\[([0-9,]*)]", "\"sections\":[{\"categoryId\":null,\"lines\":[$1]}]")
                .replaceAll("(?<=[\\[,])(\\d+)(?=[,\\]])", "{\"itemId\":$1}");
        String body = call(post("/api/v1/orders").content("{\"partyName\":\"" + party + "\",\"functions\":[" + fns + "]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long dish(String gu) throws Exception {
        String body = call(post("/api/v1/items").content("{\"nameGu\":\"" + gu + "\"}")).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }
}
