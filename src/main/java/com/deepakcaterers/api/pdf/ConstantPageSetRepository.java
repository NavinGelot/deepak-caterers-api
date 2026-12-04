package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.pdf.ConstantPageSet.Position;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConstantPageSetRepository extends JpaRepository<ConstantPageSet, Long> {

    Optional<ConstantPageSet> findByPositionAndActiveTrue(Position position);

    boolean existsByPosition(Position position);
}
