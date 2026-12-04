package com.deepakcaterers.api.order;

import com.deepakcaterers.api.order.OrderDtos.OrderRequest;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderDtos.OrderSummary;
import com.deepakcaterers.api.order.OrderDtos.StatusRequest;
import jakarta.validation.Valid;
import java.time.LocalDate;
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

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService service;

    @GetMapping
    public List<OrderSummary> list(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) OrderStatus status,
                                   @RequestParam(required = false) LocalDate from,
                                   @RequestParam(required = false) LocalDate to) {
        return service.list(q, status, from, to);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody OrderRequest req, @AuthenticationPrincipal Jwt jwt) {
        return service.create(req, Long.valueOf(jwt.getSubject()));
    }

    /** Saves the whole order (send the version you loaded; 409 ORDER_CHANGED if someone saved in between). */
    @PutMapping("/{id}")
    public OrderResponse update(@PathVariable Long id, @Valid @RequestBody OrderRequest req) {
        return service.update(id, req);
    }

    @PutMapping("/{id}/status")
    public OrderResponse setStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        return service.setStatus(id, req.status());
    }

    @PostMapping("/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse duplicate(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.duplicate(id, Long.valueOf(jwt.getSubject()));
    }

    /** Only Draft or Cancelled orders (others: 409 ORDER_NOT_DELETABLE). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
