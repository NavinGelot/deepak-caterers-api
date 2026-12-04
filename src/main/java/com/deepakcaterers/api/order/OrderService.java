package com.deepakcaterers.api.order;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.common.LocalizedName;
import com.deepakcaterers.api.menu.category.CategoryRepository;
import com.deepakcaterers.api.menu.functiontype.FunctionTypeRepository;
import com.deepakcaterers.api.menu.item.Item;
import com.deepakcaterers.api.menu.item.ItemRepository;
import com.deepakcaterers.api.menu.lookup.LookupEntity;
import com.deepakcaterers.api.menu.timeofday.TimeOfDayRepository;
import com.deepakcaterers.api.order.OrderDtos.FunctionRequest;
import com.deepakcaterers.api.order.OrderDtos.FunctionResponse;
import com.deepakcaterers.api.order.OrderDtos.LineRequest;
import com.deepakcaterers.api.order.OrderDtos.LineResponse;
import com.deepakcaterers.api.order.OrderDtos.Names;
import com.deepakcaterers.api.order.OrderDtos.OrderRequest;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderDtos.OrderSummary;
import com.deepakcaterers.api.order.OrderDtos.PartyText;
import com.deepakcaterers.api.order.OrderDtos.SectionRequest;
import com.deepakcaterers.api.order.OrderDtos.SectionResponse;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final MenuOrderRepository orders;
    private final ItemRepository items;
    private final CategoryRepository categories;
    private final FunctionTypeRepository functionTypes;
    private final TimeOfDayRepository times;

    // ---------------------------------------------------------------- read

    /**
     * Orders list, newest change first. {@code q} matches party, locality, mobile or order number;
     * {@code from} / {@code to} (both optional, inclusive) keep orders with any function in that range.
     */
    @Transactional(readOnly = true)
    public List<OrderSummary> list(String q, OrderStatus status, LocalDate from, LocalDate to) {
        String needle = q == null || q.isBlank() ? null : q.trim().toLowerCase();
        return orders.findAll().stream()
                .filter(o -> status == null || o.getStatus() == status)
                .filter(o -> (from == null && to == null) || o.getFunctions().stream().anyMatch(f ->
                        (from == null || !f.getDate().isBefore(from)) && (to == null || !f.getDate().isAfter(to))))
                .filter(o -> needle == null || matches(o, needle))
                .sorted(Comparator.comparing(MenuOrder::getUpdatedAt).reversed())
                .map(OrderService::summary)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id) {
        return response(find(id));
    }

    // ---------------------------------------------------------------- write

    @Transactional
    public OrderResponse create(OrderRequest req, Long userId) {
        MenuOrder order = new MenuOrder();
        order.setOrderNo("DC-%d-%04d".formatted(Year.now().getValue(), orders.nextOrderNumber()));
        order.setCreatedBy(userId);
        apply(order, req);
        return response(orders.save(order));
    }

    /**
     * Replaces the whole order with what the screen sends. If someone else saved in between
     * (version differs), the save is refused so nothing is silently overwritten.
     */
    @Transactional
    public OrderResponse update(Long id, OrderRequest req) {
        MenuOrder order = find(id);
        if (req.version() == null || req.version() != order.getVersion()) {
            throw ApiException.conflict("ORDER_CHANGED", "This order was changed meanwhile – reload it");
        }
        apply(order, req);
        orders.flush(); // bump version now so the response carries the new one
        return response(order);
    }

    @Transactional
    public OrderResponse setStatus(Long id, OrderStatus status) {
        MenuOrder order = find(id);
        order.setStatus(status);
        orders.flush();
        return response(order);
    }

    /** Copy of an order (e.g. a repeat customer) as a new Draft with a new number. */
    @Transactional
    public OrderResponse duplicate(Long id, Long userId) {
        OrderResponse src = response(find(id));
        OrderRequest copy = new OrderRequest(src.partyName(), src.locality(), src.venue(), src.mobile(),
                src.invocation(), src.notes(), src.gu(), src.hi(), null,
                src.functions().stream().map(f -> new FunctionRequest(f.date(), f.timeOfDayId(), f.functionTypeId(),
                        f.customTitle(), f.persons(),
                        f.sections().stream().map(s -> new SectionRequest(s.categoryId(),
                                s.lines().stream().map(l -> new LineRequest(l.itemId(), l.live(),
                                        l.choiceWithPrevious(), l.note())).toList())).toList())).toList());
        return create(copy, userId);
    }

    @Transactional
    public void delete(Long id) {
        MenuOrder order = find(id);
        if (!order.getStatus().deletable()) {
            throw ApiException.conflict("ORDER_NOT_DELETABLE", "Only Draft or Cancelled orders can be deleted");
        }
        orders.delete(order);
    }

    // ---------------------------------------------------------------- mapping

    /** Copies the request onto the order, looking up (and copying) every name it needs. */
    private void apply(MenuOrder order, OrderRequest req) {
        for (int i = 0; i < req.functions().size(); i++) {
            if (req.functions().get(i).sections().stream().allMatch(sec -> sec.lines().isEmpty())) {
                throw ApiException.badRequest("FUNCTION_NEEDS_DISH", "Function " + (i + 1) + " has no dishes");
            }
        }
        order.setPartyName(req.partyName().trim());
        order.setLocality(blankToNull(req.locality()));
        order.setVenue(blankToNull(req.venue()));
        PartyText gu = req.gu() == null ? new PartyText(null, null, null) : req.gu();
        PartyText hi = req.hi() == null ? new PartyText(null, null, null) : req.hi();
        order.setPartyNameGu(blankToNull(gu.partyName()));
        order.setLocalityGu(blankToNull(gu.locality()));
        order.setVenueGu(blankToNull(gu.venue()));
        order.setPartyNameHi(blankToNull(hi.partyName()));
        order.setLocalityHi(blankToNull(hi.locality()));
        order.setVenueHi(blankToNull(hi.venue()));
        order.setMobile(blankToNull(req.mobile()));
        order.setInvocation(blankToNull(req.invocation()));
        order.setNotes(blankToNull(req.notes()));

        Map<Long, Item> itemById = load(items, req.functions().stream()
                .flatMap(f -> f.sections().stream()).flatMap(s -> s.lines().stream())
                .map(LineRequest::itemId).collect(Collectors.toSet()), "ITEM_NOT_FOUND", Item::getId);
        Map<Long, ? extends LookupEntity> categoryById = load(categories, req.functions().stream()
                .flatMap(f -> f.sections().stream()).map(SectionRequest::categoryId)
                .filter(Objects::nonNull).collect(Collectors.toSet()), "CATEGORY_NOT_FOUND", LookupEntity::getId);
        Map<Long, ? extends LookupEntity> typeById = load(functionTypes, req.functions().stream()
                .map(FunctionRequest::functionTypeId).filter(Objects::nonNull).collect(Collectors.toSet()),
                "FUNCTION_TYPE_NOT_FOUND", LookupEntity::getId);
        Map<Long, ? extends LookupEntity> timeById = load(times, req.functions().stream()
                .map(FunctionRequest::timeOfDayId).filter(Objects::nonNull).collect(Collectors.toSet()),
                "TIME_NOT_FOUND", LookupEntity::getId);

        List<MenuFunction> functions = new ArrayList<>();
        for (FunctionRequest fr : req.functions()) {
            MenuFunction f = new MenuFunction();
            f.setDate(fr.date());
            f.setPersons(fr.persons());
            f.setCustomTitle(blankToNull(fr.customTitle()));
            f.setTimeOfDayId(fr.timeOfDayId());
            f.setTimeName(fr.timeOfDayId() == null ? null : names(timeById.get(fr.timeOfDayId())));
            f.setFunctionTypeId(fr.functionTypeId());
            f.setTypeName(fr.functionTypeId() == null ? null : names(typeById.get(fr.functionTypeId())));
            for (SectionRequest sr : fr.sections()) {
                MenuSection s = new MenuSection();
                s.setCategoryId(sr.categoryId());
                s.setName(sr.categoryId() == null ? null : names(categoryById.get(sr.categoryId())));
                for (LineRequest lr : sr.lines()) {
                    Item item = itemById.get(lr.itemId());
                    MenuLine l = new MenuLine();
                    l.setItemId(item.getId());
                    l.setName(new LocalizedName(item.getNameGu(), item.getNameHi(), item.getNameEn()));
                    l.setLive(lr.isLive());
                    // the first dish of a section can't be "or" the previous one
                    l.setChoiceWithPrevious(lr.isChoiceWithPrevious() && !s.getLines().isEmpty());
                    l.setNote(blankToNull(lr.note()));
                    s.addLine(l);
                }
                f.addSection(s);
            }
            functions.add(f);
        }
        order.replaceFunctions(functions);
    }

    private static <T> Map<Long, T> load(JpaRepository<T, Long> repo, Set<Long> ids, String code,
                                         Function<T, Long> idOf) {
        if (ids.isEmpty()) return Map.of();
        Map<Long, T> found = repo.findAllById(ids).stream().collect(Collectors.toMap(idOf, Function.identity()));
        Set<Long> missing = new HashSet<>(ids);
        missing.removeAll(found.keySet());
        if (!missing.isEmpty()) {
            throw ApiException.badRequest(code, "Unknown id(s): " + missing);
        }
        return found;
    }

    private static LocalizedName names(LookupEntity e) {
        return new LocalizedName(e.getNameGu(), e.getNameHi(), e.getNameEn());
    }

    private static OrderResponse response(MenuOrder o) {
        return new OrderResponse(o.getId(), o.getOrderNo(), o.getPartyName(), o.getLocality(), o.getVenue(),
                o.getMobile(), o.getInvocation(), o.getNotes(),
                new PartyText(o.getPartyNameGu(), o.getLocalityGu(), o.getVenueGu()),
                new PartyText(o.getPartyNameHi(), o.getLocalityHi(), o.getVenueHi()),
                o.getStatus(), o.getVersion(),
                o.getCreatedAt(), o.getUpdatedAt(),
                o.getFunctions().stream().map(f -> new FunctionResponse(
                        f.getDate(), f.getTimeOfDayId(), Names.of(f.getTimeName()),
                        f.getFunctionTypeId(), Names.of(f.getTypeName()), f.getCustomTitle(), f.getPersons(),
                        f.getSections().stream().map(s -> new SectionResponse(s.getCategoryId(), Names.of(s.getName()),
                                s.getLines().stream().map(l -> new LineResponse(l.getItemId(), Names.of(l.getName()),
                                        l.isLive(), l.isChoiceWithPrevious(), l.getNote())).toList())).toList()))
                        .toList());
    }

    private static OrderSummary summary(MenuOrder o) {
        Collection<MenuFunction> fs = o.getFunctions();
        LocalDate first = fs.stream().map(MenuFunction::getDate).min(LocalDate::compareTo).orElse(null);
        LocalDate last = fs.stream().map(MenuFunction::getDate).max(LocalDate::compareTo).orElse(null);
        int persons = fs.stream().mapToInt(MenuFunction::getPersons).sum();
        return new OrderSummary(o.getId(), o.getOrderNo(), o.getPartyName(), o.getLocality(), o.getMobile(),
                o.getStatus(), first, last, fs.size(), persons, o.getUpdatedAt());
    }

    private static boolean matches(MenuOrder o, String needle) {
        return contains(o.getPartyName(), needle) || contains(o.getLocality(), needle)
                || contains(o.getPartyNameGu(), needle) || contains(o.getPartyNameHi(), needle)
                || contains(o.getLocalityGu(), needle) || contains(o.getLocalityHi(), needle)
                || contains(o.getMobile(), needle) || contains(o.getOrderNo(), needle);
    }

    private static boolean contains(String s, String needle) {
        return s != null && s.toLowerCase().contains(needle);
    }

    private MenuOrder find(Long id) {
        return orders.findById(id).orElseThrow(() -> ApiException.notFound("ORDER_NOT_FOUND", "Order not found"));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
