package com.deepakcaterers.api.inventory;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRateRepository extends JpaRepository<ProductRate, Long> {

    List<ProductRate> findAllByProductIdOrderByEffectiveFromDescIdDesc(Long productId);

    /** The rate that applies on a date: the latest change on or before it. */
    Optional<ProductRate> findFirstByProductIdAndEffectiveFromLessThanEqualOrderByEffectiveFromDescIdDesc(
            Long productId, java.time.LocalDate date);

    Optional<ProductRate> findFirstByProductIdOrderByEffectiveFromDescIdDesc(Long productId);

    /** The first rate ever entered – used for dates before it. */
    Optional<ProductRate> findFirstByProductIdOrderByEffectiveFromAscIdAsc(Long productId);
}
