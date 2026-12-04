package com.deepakcaterers.api.menu.lookup;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface LookupRepository<T extends LookupEntity> extends JpaRepository<T, Long> {

    List<T> findAllByOrderBySortOrderAscIdAsc();

    List<T> findAllByActiveTrueOrderBySortOrderAscIdAsc();

    boolean existsByNameGuIgnoreCase(String nameGu);

    boolean existsByNameGuIgnoreCaseAndIdNot(String nameGu, Long id);

    @Query("select coalesce(max(e.sortOrder), 0) from #{#entityName} e")
    int maxSortOrder();
}
