package com.deepakcaterers.api.inventory;

import com.deepakcaterers.api.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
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

/** Suppliers: list (?activeOnly), add, edit / hide, delete (only when no raw material uses it). */
@RestController
@RequestMapping("/api/v1/suppliers")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierRepository suppliers;
    private final ProductRepository products;

    public record SupplierRequest(
            @NotBlank @Size(max = 150) String name,
            @Pattern(regexp = "^$|^[0-9]{10}$", message = "10 digits") String mobile,
            @Size(max = 300) String address,
            @Size(max = 500) String notes,
            Boolean active) {
    }

    public record SupplierResponse(Long id, String name, String mobile, String address, String notes, boolean active,
                                   long productCount) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<SupplierResponse> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return suppliers.findAllByOrderByNameAsc().stream()
                .filter(s -> !activeOnly || s.isActive())
                .map(this::response)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public SupplierResponse create(@Valid @RequestBody SupplierRequest req) {
        if (suppliers.existsByNameIgnoreCase(req.name().trim())) throw nameTaken();
        Supplier s = new Supplier();
        apply(s, req);
        s.setActive(req.active() == null || req.active());
        return response(suppliers.save(s));
    }

    @PutMapping("/{id}")
    @Transactional
    public SupplierResponse update(@PathVariable Long id, @Valid @RequestBody SupplierRequest req) {
        Supplier s = find(id);
        if (suppliers.existsByNameIgnoreCaseAndIdNot(req.name().trim(), id)) throw nameTaken();
        apply(s, req);
        if (req.active() != null) s.setActive(req.active());
        return response(suppliers.saveAndFlush(s));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable Long id) {
        Supplier s = find(id);
        if (products.countBySupplierId(id) > 0) {
            throw ApiException.conflict("IN_USE", "Raw materials use this supplier – hide it instead of deleting");
        }
        suppliers.delete(s);
    }

    private static void apply(Supplier s, SupplierRequest req) {
        s.setName(req.name().trim());
        s.setMobile(blank(req.mobile()));
        s.setAddress(blank(req.address()));
        s.setNotes(blank(req.notes()));
    }

    private SupplierResponse response(Supplier s) {
        return new SupplierResponse(s.getId(), s.getName(), s.getMobile(), s.getAddress(), s.getNotes(), s.isActive(),
                products.countBySupplierId(s.getId()));
    }

    private Supplier find(Long id) {
        return suppliers.findById(id).orElseThrow(() -> ApiException.notFound("NOT_FOUND", "Supplier not found"));
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static ApiException nameTaken() {
        return ApiException.conflict("NAME_TAKEN", "A supplier with this name already exists");
    }
}
