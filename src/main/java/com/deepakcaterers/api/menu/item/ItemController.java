package com.deepakcaterers.api.menu.item;

import com.deepakcaterers.api.menu.item.ItemDtos.ItemRequest;
import com.deepakcaterers.api.menu.item.ItemDtos.ItemResponse;
import com.deepakcaterers.api.menu.item.ItemService.Filter;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dishes.
 * GET /api/v1/items?q=શીરો&categoryId=4&uncategorized=false&activeOnly=true
 * (q searches Gujarati, Hindi and English names)
 */
@RestController
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService service;

    @GetMapping
    public List<ItemResponse> list(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) Long categoryId,
                                   @RequestParam(defaultValue = "false") boolean uncategorized,
                                   @RequestParam(defaultValue = "false") boolean activeOnly) {
        return service.list(new Filter(q, categoryId, uncategorized, activeOnly));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResponse create(@Valid @RequestBody ItemRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public ItemResponse update(@PathVariable Long id, @Valid @RequestBody ItemRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
