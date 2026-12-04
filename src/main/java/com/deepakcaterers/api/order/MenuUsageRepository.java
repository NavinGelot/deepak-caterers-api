package com.deepakcaterers.api.order;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * "Is this master-data entry used on any order?" – dishes, categories, function types and
 * times that orders or templates use can only be hidden, never deleted.
 */
public interface MenuUsageRepository extends Repository<MenuOrder, Long> {

    default boolean itemUsed(Long id) {
        return itemOnOrders(id) || itemInTemplates(id);
    }

    default boolean categoryUsed(Long id) {
        return categoryOnOrders(id) || categoryInTemplates(id);
    }

    default boolean functionTypeUsed(Long id) {
        return functionTypeOnOrders(id) || functionTypeInTemplates(id);
    }

    default boolean timeOfDayUsed(Long id) {
        return timeOfDayOnOrders(id) || timeOfDayInTemplates(id);
    }

    @Query("select count(l) > 0 from MenuLine l where l.itemId = :id")
    boolean itemOnOrders(@Param("id") Long id);

    @Query("select count(l) > 0 from TemplateLine l where l.itemId = :id")
    boolean itemInTemplates(@Param("id") Long id);

    @Query("select count(s) > 0 from MenuSection s where s.categoryId = :id")
    boolean categoryOnOrders(@Param("id") Long id);

    @Query("select count(s) > 0 from TemplateSection s where s.categoryId = :id")
    boolean categoryInTemplates(@Param("id") Long id);

    @Query("select count(f) > 0 from MenuFunction f where f.functionTypeId = :id")
    boolean functionTypeOnOrders(@Param("id") Long id);

    @Query("select count(t) > 0 from MenuTemplate t where t.functionTypeId = :id")
    boolean functionTypeInTemplates(@Param("id") Long id);

    @Query("select count(f) > 0 from MenuFunction f where f.timeOfDayId = :id")
    boolean timeOfDayOnOrders(@Param("id") Long id);

    @Query("select count(t) > 0 from MenuTemplate t where t.timeOfDayId = :id")
    boolean timeOfDayInTemplates(@Param("id") Long id);
}
