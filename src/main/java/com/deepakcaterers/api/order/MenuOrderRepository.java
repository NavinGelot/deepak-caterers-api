package com.deepakcaterers.api.order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MenuOrderRepository extends JpaRepository<MenuOrder, Long> {

    @Query(value = "select nextval('menu_order_no_seq')", nativeQuery = true)
    long nextOrderNumber();
}
