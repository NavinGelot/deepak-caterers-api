package com.deepakcaterers.api.template;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.menu.category.CategoryRepository;
import com.deepakcaterers.api.menu.functiontype.FunctionTypeRepository;
import com.deepakcaterers.api.menu.item.ItemRepository;
import com.deepakcaterers.api.menu.timeofday.TimeOfDayRepository;
import com.deepakcaterers.api.order.OrderDtos.LineRequest;
import com.deepakcaterers.api.order.OrderDtos.SectionRequest;
import com.deepakcaterers.api.template.TemplateDtos.LineResponse;
import com.deepakcaterers.api.template.TemplateDtos.SectionResponse;
import com.deepakcaterers.api.template.TemplateDtos.TemplateRequest;
import com.deepakcaterers.api.template.TemplateDtos.TemplateResponse;
import java.util.ArrayList;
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
public class TemplateService {

    private final MenuTemplateRepository templates;
    private final ItemRepository items;
    private final CategoryRepository categories;
    private final FunctionTypeRepository functionTypes;
    private final TimeOfDayRepository times;

    @Transactional(readOnly = true)
    public List<TemplateResponse> list(boolean activeOnly) {
        return templates.findAllByOrderBySortOrderAscIdAsc().stream()
                .filter(t -> !activeOnly || t.isActive())
                .map(TemplateService::response)
                .toList();
    }

    @Transactional(readOnly = true)
    public TemplateResponse get(Long id) {
        return response(find(id));
    }

    @Transactional
    public TemplateResponse create(TemplateRequest req) {
        String name = req.name().trim();
        if (templates.existsByNameIgnoreCase(name)) throw nameTaken();
        MenuTemplate t = new MenuTemplate();
        t.setSortOrder(templates.maxSortOrder() + 1);
        apply(t, req);
        return response(templates.save(t));
    }

    @Transactional
    public TemplateResponse update(Long id, TemplateRequest req) {
        MenuTemplate t = find(id);
        if (templates.existsByNameIgnoreCaseAndIdNot(req.name().trim(), id)) throw nameTaken();
        apply(t, req);
        return response(templates.saveAndFlush(t));
    }

    /** Display order = exactly these ids (the complete list). */
    @Transactional
    public List<TemplateResponse> reorder(List<Long> ids) {
        List<MenuTemplate> all = templates.findAll();
        if (ids.size() != all.size() || !new HashSet<>(ids).equals(
                all.stream().map(MenuTemplate::getId).collect(Collectors.toSet()))) {
            throw ApiException.badRequest("REORDER_MISMATCH", "The list changed meanwhile – reload and try again");
        }
        Map<Long, MenuTemplate> byId = all.stream().collect(Collectors.toMap(MenuTemplate::getId, Function.identity()));
        for (int i = 0; i < ids.size(); i++) byId.get(ids.get(i)).setSortOrder(i + 1);
        return list(false);
    }

    /** Templates are never on a sent menu, so they can always be deleted. */
    @Transactional
    public void delete(Long id) {
        templates.delete(find(id));
    }

    // ---------------------------------------------------------------- helpers

    private void apply(MenuTemplate t, TemplateRequest req) {
        t.setName(req.name().trim());
        if (req.functionTypeId() != null) check(functionTypes, Set.of(req.functionTypeId()), "FUNCTION_TYPE_NOT_FOUND");
        if (req.timeOfDayId() != null) check(times, Set.of(req.timeOfDayId()), "TIME_NOT_FOUND");
        t.setFunctionTypeId(req.functionTypeId());
        t.setTimeOfDayId(req.timeOfDayId());
        if (req.active() != null) t.setActive(req.active());

        check(items, req.sections().stream().flatMap(s -> s.lines().stream()).map(LineRequest::itemId)
                .collect(Collectors.toSet()), "ITEM_NOT_FOUND");
        check(categories, req.sections().stream().map(SectionRequest::categoryId).filter(Objects::nonNull)
                .collect(Collectors.toSet()), "CATEGORY_NOT_FOUND");

        List<TemplateSection> sections = new ArrayList<>();
        for (SectionRequest sr : req.sections()) {
            TemplateSection s = new TemplateSection();
            s.setCategoryId(sr.categoryId());
            for (LineRequest lr : sr.lines()) {
                TemplateLine l = new TemplateLine();
                l.setItemId(lr.itemId());
                l.setLive(lr.isLive());
                l.setChoiceWithPrevious(lr.isChoiceWithPrevious() && !s.getLines().isEmpty());
                l.setNote(lr.note() == null || lr.note().isBlank() ? null : lr.note().trim());
                s.addLine(l);
            }
            sections.add(s);
        }
        t.replaceSections(sections);
    }

    private static <T> void check(JpaRepository<T, Long> repo, Set<Long> ids, String code) {
        if (!ids.isEmpty() && repo.findAllById(ids).size() != ids.size()) {
            throw ApiException.badRequest(code, "Unknown id(s) in " + ids);
        }
    }

    private MenuTemplate find(Long id) {
        return templates.findById(id).orElseThrow(() -> ApiException.notFound("TEMPLATE_NOT_FOUND", "Template not found"));
    }

    private static ApiException nameTaken() {
        return ApiException.conflict("NAME_TAKEN", "A template with this name already exists");
    }

    private static TemplateResponse response(MenuTemplate t) {
        int dishes = t.getSections().stream().mapToInt(s -> s.getLines().size()).sum();
        return new TemplateResponse(t.getId(), t.getName(), t.getFunctionTypeId(), t.getTimeOfDayId(), t.isActive(),
                t.getSortOrder(), dishes, t.getUpdatedAt(),
                t.getSections().stream().map(s -> new SectionResponse(s.getCategoryId(),
                        s.getLines().stream().map(l -> new LineResponse(l.getItemId(), l.isLive(),
                                l.isChoiceWithPrevious(), l.getNote())).toList())).toList());
    }
}
