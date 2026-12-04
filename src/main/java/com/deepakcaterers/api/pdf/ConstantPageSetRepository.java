package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.pdf.ConstantPageSet.Position;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConstantPageSetRepository extends JpaRepository<ConstantPageSet, Long> {

    Optional<ConstantPageSet> findByPositionAndActiveTrue(Position position);

    boolean existsByPosition(Position position);

    /** All versions without the files, newest first. */
    @Query("""
            select new com.deepakcaterers.api.pdf.ConstantPageSetRepository$Info(
                c.id, c.position, c.fileName, c.pageCount, c.sizeBytes, c.active, c.uploadedAt, u.displayName,
                (select count(g) from GeneratedPdf g where g.frontId = c.id or g.backId = c.id))
            from ConstantPageSet c left join AppUser u on u.id = c.uploadedBy
            order by c.uploadedAt desc, c.id desc""")
    List<Info> versions();

    record Info(Long id, Position position, String fileName, int pageCount, int sizeBytes, boolean active,
                Instant uploadedAt, String uploadedByName, long usedByPdfs) {
    }

    @Modifying
    @Query("update ConstantPageSet c set c.active = false where c.position = :position and c.active = true")
    void deactivate(@Param("position") Position position);
}
