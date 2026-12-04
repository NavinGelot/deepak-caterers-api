package com.deepakcaterers.api.inventory;

import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/v1/units – the fixed list of units (read-only). */
@RestController
@RequestMapping("/api/v1/units")
@RequiredArgsConstructor
public class UnitController {

    private final UnitRepository units;

    public record UnitResponse(Long id, String code, String nameGu, String nameHi, String nameEn, Unit.Kind kind,
                               String baseCode, BigDecimal factor, boolean base) {
        static UnitResponse of(Unit u) {
            return new UnitResponse(u.getId(), u.getCode(), u.getNameGu(), u.getNameHi(), u.getNameEn(), u.getKind(),
                    u.getBaseCode(), u.getFactor(), u.isBase());
        }
    }

    @GetMapping
    public List<UnitResponse> list() {
        return units.findAllByOrderBySortOrderAsc().stream().map(UnitResponse::of).toList();
    }
}
