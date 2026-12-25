package com.deepakcaterers.api.inquiry;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InquiryRepository extends JpaRepository<Inquiry, Long> {

    List<Inquiry> findAllByOrderByCreatedAtDescIdDesc(Limit limit);

    List<Inquiry> findAllByStatusOrderByCreatedAtDescIdDesc(InquiryStatus status, Limit limit);

    long countByStatus(InquiryStatus status);
}
