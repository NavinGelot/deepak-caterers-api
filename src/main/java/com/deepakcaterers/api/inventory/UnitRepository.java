package com.deepakcaterers.api.inventory;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnitRepository extends JpaRepository<Unit, Long> {

    List<Unit> findAllByOrderBySortOrderAsc();
}
