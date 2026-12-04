package com.deepakcaterers.api.order;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * "Is this master-data entry used on any order?" – dishes, categories, function types and
 * times that orders use can only be hidden, never deleted.
 */
public interface MenuUsageRepository extends Repository<MenuOrder, Long> {

    @Query("select count(l) > 0 from MenuLine l where l.itemId = :id")
    boolean itemUsed(@Param("id") Long id);

    @Query("select count(s) > 0 from MenuSection s where s.categoryId = :id")
    boolean categoryUsed(@Param("id") Long id);

    @Query("select count(f) > 0 from MenuFunction f where f.functionTypeId = :id")
    boolean functionTypeUsed(@Param("id") Long id);

    @Query("select count(f) > 0 from MenuFunction f where f.timeOfDayId = :id")
    boolean timeOfDayUsed(@Param("id") Long id);
}
