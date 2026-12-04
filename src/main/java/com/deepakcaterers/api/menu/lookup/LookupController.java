package com.deepakcaterers.api.menu.lookup;

import com.deepakcaterers.api.menu.lookup.LookupDtos.LookupRequest;
import com.deepakcaterers.api.menu.lookup.LookupDtos.LookupResponse;
import com.deepakcaterers.api.menu.lookup.LookupDtos.ReorderRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Same endpoints for every master list; subclasses add @RestController + @RequestMapping:
 * <pre>
 * GET    /            ?activeOnly=true for the Menu Builder (hidden entries left out)
 * POST   /            add
 * PUT    /{id}        edit names / show-hide
 * PUT    /order       { ids: [...] } new display order (complete list)
 * DELETE /{id}        only when unused, otherwise 409 IN_USE (hide instead)
 * </pre>
 */
public abstract class LookupController<T extends LookupEntity> {

    private final LookupService<T> service;

    protected LookupController(LookupService<T> service) {
        this.service = service;
    }

    @GetMapping
    public List<LookupResponse> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return service.list(activeOnly);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LookupResponse create(@Valid @RequestBody LookupRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public LookupResponse update(@PathVariable Long id, @Valid @RequestBody LookupRequest req) {
        return service.update(id, req);
    }

    @PutMapping("/order")
    public List<LookupResponse> reorder(@Valid @RequestBody ReorderRequest req) {
        return service.reorder(req.ids());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
