package com.deepakcaterers.api.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    boolean existsByGroupId(Long groupId);

    long countBySupplierId(Long supplierId);

    boolean existsByNameGuIgnoreCase(String nameGu);

    boolean existsByNameGuIgnoreCaseAndIdNot(String nameGu, Long id);
}
