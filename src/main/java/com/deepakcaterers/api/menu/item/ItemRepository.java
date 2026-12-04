package com.deepakcaterers.api.menu.item;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

    boolean existsByNameGuIgnoreCase(String nameGu);

    boolean existsByNameGuIgnoreCaseAndIdNot(String nameGu, Long id);

    boolean existsByCategoryId(Long categoryId);
}
