package com.deepakcaterers.api.requirement;

import com.deepakcaterers.api.requirement.RequirementDtos.Requirements;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/v1/orders/{id}/requirements – raw materials, quantities and cost of the saved order. */
@RestController
@RequiredArgsConstructor
public class RequirementController {

    private final RequirementService service;

    @GetMapping("/api/v1/orders/{orderId}/requirements")
    public Requirements requirements(@PathVariable Long orderId) {
        return service.calculate(orderId);
    }
}
