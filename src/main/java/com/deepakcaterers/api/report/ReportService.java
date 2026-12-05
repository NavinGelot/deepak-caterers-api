package com.deepakcaterers.api.report;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.order.OrderDtos.Names;
import com.deepakcaterers.api.order.OrderStatus;
import com.deepakcaterers.api.report.ReportDtos.Cards;
import com.deepakcaterers.api.report.ReportDtos.Dashboard;
import com.deepakcaterers.api.report.ReportDtos.Month;
import com.deepakcaterers.api.report.ReportDtos.TopDish;
import com.deepakcaterers.api.report.ReportDtos.Upcoming;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    static final int TOP_DISHES = 10;
    static final int UPCOMING_DAYS = 30;

    private final JdbcClient jdbc;

    public Dashboard dashboard(LocalDate today, Integer year) {
        int y = year == null ? today.getYear() : year;
        if (y < 2000 || y > 2100) {
            throw ApiException.badRequest("BAD_YEAR", "Year must be between 2000 and 2100");
        }
        TreeSet<Integer> years = new TreeSet<>(jdbc.sql("""
                select distinct extract(year from f.event_date)::int
                from menu_function f join menu_order o on o.id = f.order_id
                where o.status <> 'CANCELLED'""").query(Integer.class).list());
        years.add(today.getYear());
        years.add(y);
        return new Dashboard(today, cards(today), upcoming(today), y,
                new ArrayList<>(years.descendingSet()), months(y), topDishes(y));
    }

    private Cards cards(LocalDate today) {
        record Window(int functions, long persons) {
        }
        String sql = """
                select count(*)::int, coalesce(sum(f.persons), 0)
                from menu_function f join menu_order o on o.id = f.order_id
                where o.status <> 'CANCELLED' and f.event_date between :from and :to""";
        var w7 = jdbc.sql(sql).param("from", today).param("to", today.plusDays(6))
                .query((rs, n) -> new Window(rs.getInt(1), rs.getLong(2))).single();
        var w30 = jdbc.sql(sql).param("from", today).param("to", today.plusDays(UPCOMING_DAYS - 1))
                .query((rs, n) -> new Window(rs.getInt(1), rs.getLong(2))).single();
        String orders = """
                select count(*)::int from menu_order o
                where o.status in (:statuses)
                  and exists (select 1 from menu_function f where f.order_id = o.id and f.event_date >= :today)""";
        int waiting = jdbc.sql(orders).param("statuses", List.of("DRAFT", "QUOTED")).param("today", today)
                .query(Integer.class).single();
        int confirmed = jdbc.sql(orders).param("statuses", List.of("CONFIRMED")).param("today", today)
                .query(Integer.class).single();
        return new Cards(w7.functions(), w7.persons(), w30.functions(), w30.persons(), waiting, confirmed);
    }

    private List<Upcoming> upcoming(LocalDate today) {
        return jdbc.sql("""
                select o.id, o.order_no, o.party_name, o.party_name_gu, o.party_name_hi, o.status,
                       f.event_date, f.time_gu, f.time_hi, f.time_en, f.type_gu, f.type_hi, f.type_en,
                       f.custom_title, f.persons
                from menu_function f join menu_order o on o.id = f.order_id
                where o.status <> 'CANCELLED' and f.event_date between :from and :to
                order by f.event_date, o.order_no, f.position
                limit 100""")
                .param("from", today).param("to", today.plusDays(UPCOMING_DAYS - 1))
                .query((rs, n) -> new Upcoming(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), OrderStatus.valueOf(rs.getString(6)), rs.getObject(7, LocalDate.class),
                        names(rs, 8), names(rs, 11), rs.getString(14), rs.getInt(15)))
                .list();
    }

    private List<Month> months(int year) {
        Month[] months = new Month[12];
        for (int m = 0; m < 12; m++) {
            months[m] = new Month(m + 1, 0, 0, 0);
        }
        jdbc.sql("""
                select extract(month from f.event_date)::int, count(distinct o.id)::int, count(*)::int,
                       coalesce(sum(f.persons), 0)
                from menu_function f join menu_order o on o.id = f.order_id
                where o.status <> 'CANCELLED' and f.event_date between :from and :to
                group by 1""")
                .param("from", LocalDate.of(year, 1, 1)).param("to", LocalDate.of(year, 12, 31))
                .query((rs, n) -> new Month(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getLong(4)))
                .list()
                .forEach(m -> months[m.month() - 1] = m);
        return List.of(months);
    }

    private List<TopDish> topDishes(int year) {
        return jdbc.sql("""
                select i.id, i.name_gu, i.name_hi, i.name_en, count(*)::int, coalesce(sum(x.persons), 0)
                from (select distinct l.item_id, f.id as function_id, f.persons
                      from menu_line l
                      join menu_section s on s.id = l.section_id
                      join menu_function f on f.id = s.function_id
                      join menu_order o on o.id = f.order_id
                      where o.status <> 'CANCELLED' and f.event_date between :from and :to) x
                join item i on i.id = x.item_id
                group by i.id, i.name_gu, i.name_hi, i.name_en
                order by 5 desc, 6 desc, i.name_gu
                limit :top""")
                .param("from", LocalDate.of(year, 1, 1)).param("to", LocalDate.of(year, 12, 31))
                .param("top", TOP_DISHES)
                .query((rs, n) -> new TopDish(rs.getLong(1), names(rs, 2), rs.getInt(5), rs.getLong(6)))
                .list();
    }

    private static Names names(ResultSet rs, int first) throws SQLException {
        String gu = rs.getString(first);
        return gu == null ? null : new Names(gu, rs.getString(first + 1), rs.getString(first + 2));
    }
}
