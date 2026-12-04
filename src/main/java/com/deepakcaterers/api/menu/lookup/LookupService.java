package com.deepakcaterers.api.menu.lookup;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.menu.lookup.LookupDtos.LookupRequest;
import com.deepakcaterers.api.menu.lookup.LookupDtos.LookupResponse;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

/**
 * List / add / edit / reorder / delete for one master list. Subclasses only say how to
 * create a new entity and whether an entry is still used elsewhere (then it can only be hidden).
 */
public abstract class LookupService<T extends LookupEntity> {

    protected final LookupRepository<T> repository;

    protected LookupService(LookupRepository<T> repository) {
        this.repository = repository;
    }

    protected abstract T newEntity();

    /** True when other data (dishes, orders) points at this entry, so it can't be deleted. */
    protected boolean isInUse(Long id) {
        return false;
    }

    @Transactional(readOnly = true)
    public List<LookupResponse> list(boolean activeOnly) {
        List<T> all = activeOnly
                ? repository.findAllByActiveTrueOrderBySortOrderAscIdAsc()
                : repository.findAllByOrderBySortOrderAscIdAsc();
        return all.stream().map(LookupResponse::of).toList();
    }

    @Transactional
    public LookupResponse create(LookupRequest req) {
        if (repository.existsByNameGuIgnoreCase(req.nameGu().trim())) {
            throw nameTaken();
        }
        T entity = newEntity();
        entity.setNames(req.nameGu(), req.nameHi(), req.nameEn());
        entity.setActive(req.active() == null || req.active());
        entity.setSortOrder(repository.maxSortOrder() + 1); // new entries go to the end
        return LookupResponse.of(repository.save(entity));
    }

    @Transactional
    public LookupResponse update(Long id, LookupRequest req) {
        T entity = find(id);
        if (repository.existsByNameGuIgnoreCaseAndIdNot(req.nameGu().trim(), id)) {
            throw nameTaken();
        }
        entity.setNames(req.nameGu(), req.nameHi(), req.nameEn());
        if (req.active() != null) {
            entity.setActive(req.active());
        }
        return LookupResponse.of(entity);
    }

    /** Sets the display order to exactly the given ids, which must be the complete list. */
    @Transactional
    public List<LookupResponse> reorder(List<Long> ids) {
        List<T> all = repository.findAll();
        if (ids.size() != all.size() || !new HashSet<>(ids).equals(
                all.stream().map(LookupEntity::getId).collect(Collectors.toSet()))) {
            throw ApiException.badRequest("REORDER_MISMATCH", "The list changed meanwhile – reload and try again");
        }
        Map<Long, T> byId = all.stream().collect(Collectors.toMap(LookupEntity::getId, Function.identity()));
        for (int i = 0; i < ids.size(); i++) {
            byId.get(ids.get(i)).setSortOrder(i + 1);
        }
        return list(false);
    }

    @Transactional
    public void delete(Long id) {
        T entity = find(id);
        if (isInUse(id)) {
            throw ApiException.conflict("IN_USE", "This entry is in use – hide it instead of deleting");
        }
        repository.delete(entity);
    }

    private T find(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("NOT_FOUND", "Not found"));
    }

    private static ApiException nameTaken() {
        return ApiException.conflict("NAME_TAKEN", "An entry with this Gujarati name already exists");
    }
}
