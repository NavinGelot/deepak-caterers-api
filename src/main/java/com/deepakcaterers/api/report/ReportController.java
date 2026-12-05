package com.deepakcaterers.api.report;

import com.deepakcaterers.api.report.ReportDtos.Dashboard;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/v1/reports/dashboard?year=2026 – cards and upcoming functions are always from today (India time). */
@RestController
@RequiredArgsConstructor
public class ReportController {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final ReportService service;
    private final Clock clock;

    @GetMapping("/api/v1/reports/dashboard")
    public Dashboard dashboard(@RequestParam(required = false) Integer year) {
        return service.dashboard(LocalDate.now(clock.withZone(INDIA)), year);
    }
}
