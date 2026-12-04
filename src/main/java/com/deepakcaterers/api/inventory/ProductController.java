package com.deepakcaterers.api.inventory;

import com.deepakcaterers.api.inventory.ProductDtos.ProductRequest;
import com.deepakcaterers.api.inventory.ProductDtos.ProductResponse;
import com.deepakcaterers.api.inventory.ProductDtos.RateResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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
 * Raw materials. GET /?q&groupId&activeOnly · POST · PUT /{id} · DELETE /{id} · GET /{id}/rates
 * A changed rate is added to the history (from {@code rateFrom}, default today).
 */
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService service;

    @GetMapping
    public List<ProductResponse> list(@RequestParam(required = false) String q,
                                      @RequestParam(required = false) Long groupId,
                                      @RequestParam(defaultValue = "false") boolean activeOnly) {
        return service.list(new ProductService.Filter(q, groupId, activeOnly));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody ProductRequest req, @AuthenticationPrincipal Jwt jwt) {
        return service.create(req, Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest req,
                                  @AuthenticationPrincipal Jwt jwt) {
        return service.update(id, req, Long.valueOf(jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/{id}/rates")
    public List<RateResponse> rates(@PathVariable Long id) {
        return service.rateHistory(id);
    }
}
