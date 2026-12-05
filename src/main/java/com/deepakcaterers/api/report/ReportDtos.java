package com.deepakcaterers.api.report;

import com.deepakcaterers.api.order.OrderDtos.Names;
import com.deepakcaterers.api.order.OrderStatus;
import java.time.LocalDate;
import java.util.List;

/** Simple, high-level numbers for the dashboard. Cancelled orders are never counted. */
public final class ReportDtos {

    private ReportDtos() {
    }

    public record Dashboard(
            LocalDate today, Cards cards, List<Upcoming> upcoming,
            int year, List<Integer> years, List<Month> months, List<TopDish> topDishes) {
    }

    /**
     * next7 / next30: functions from today on (today included).
     * waiting: Draft or Quoted orders that still have a function from today on.
     * confirmed: Confirmed orders that still have a function from today on.
     */
    public record Cards(
            int functionsNext7, long personsNext7, int functionsNext30, long personsNext30,
            int waiting, int confirmed) {
    }

    /** One function in the next 30 days. */
    public record Upcoming(
            Long orderId, String orderNo, String partyName, String partyNameGu, String partyNameHi,
            OrderStatus status, LocalDate date, Names timeName, Names typeName, String customTitle, int persons) {
    }

    /** month = 1..12; orders = orders that have at least one function in that month. */
    public record Month(int month, int orders, int functions, long persons) {
    }

    /** times = number of functions the dish was served at; persons = persons at those functions. */
    public record TopDish(Long itemId, Names name, int times, long persons) {
    }
}
