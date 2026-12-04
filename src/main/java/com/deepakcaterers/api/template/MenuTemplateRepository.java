package com.deepakcaterers.api.template;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MenuTemplateRepository extends JpaRepository<MenuTemplate, Long> {

    List<MenuTemplate> findAllByOrderBySortOrderAscIdAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    @Query("select coalesce(max(t.sortOrder), 0) from MenuTemplate t")
    int maxSortOrder();
}
