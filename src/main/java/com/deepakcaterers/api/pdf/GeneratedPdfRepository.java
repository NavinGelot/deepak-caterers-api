package com.deepakcaterers.api.pdf;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GeneratedPdfRepository extends JpaRepository<GeneratedPdf, Long> {

    /** History row without the file itself. */
    record Info(Long id, String language, String fileName, int orderVersion, int menuPageCount, Instant createdAt,
                String createdByName) {
    }

    @Query("""
            select new com.deepakcaterers.api.pdf.GeneratedPdfRepository$Info(
                p.id, p.language, p.fileName, p.orderVersion, p.menuPageCount, p.createdAt, u.displayName)
            from GeneratedPdf p left join AppUser u on u.id = p.createdBy
            where p.orderId = :orderId order by p.createdAt desc, p.id desc""")
    List<Info> history(@Param("orderId") Long orderId);

    Optional<GeneratedPdf> findByIdAndOrderId(Long id, Long orderId);

    boolean existsByFrontIdOrBackId(Long frontId, Long backId);
}
