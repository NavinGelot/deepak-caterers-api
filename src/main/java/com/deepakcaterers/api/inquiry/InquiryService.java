package com.deepakcaterers.api.inquiry;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.inquiry.InquiryDtos.InquiryRequest;
import com.deepakcaterers.api.inquiry.InquiryDtos.InquiryResponse;
import com.deepakcaterers.api.inquiry.InquiryDtos.NewCount;
import com.deepakcaterers.api.inquiry.InquiryDtos.PublicOccasion;
import com.deepakcaterers.api.menu.functiontype.FunctionType;
import com.deepakcaterers.api.menu.functiontype.FunctionTypeRepository;
import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InquiryService {

    /** The list shows the newest ones; far more than anybody scrolls through. */
    private static final Limit NEWEST = Limit.of(500);
    private static final Pattern INDIAN_MOBILE = Pattern.compile("[6-9]\\d{9}");

    private final InquiryRepository inquiries;
    private final FunctionTypeRepository functionTypes;
    private final InquiryLimiter limiter;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<PublicOccasion> occasions() {
        return functionTypes.findAllByActiveTrueOrderBySortOrderAscIdAsc().stream()
                .map(f -> new PublicOccasion(f.getId(), f.getNameGu(), f.getNameHi(), f.getNameEn()))
                .toList();
    }

    @Transactional
    public void submit(InquiryRequest req, String address) {
        String mobile = normalizeMobile(req.mobile());
        limiter.check(address);
        // an occasion hidden or deleted while the visitor had the page open must not lose the inquiry
        FunctionType type = req.functionTypeId() == null ? null
                : functionTypes.findById(req.functionTypeId()).filter(FunctionType::isActive).orElse(null);
        String name = req.name() == null || req.name().isBlank() ? null : req.name().trim();
        inquiries.save(new Inquiry(name, mobile, type, clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<InquiryResponse> list(InquiryStatus status) {
        List<Inquiry> found = status == null
                ? inquiries.findAllByOrderByCreatedAtDescIdDesc(NEWEST)
                : inquiries.findAllByStatusOrderByCreatedAtDescIdDesc(status, NEWEST);
        return found.stream().map(InquiryResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public NewCount newCount() {
        return new NewCount(inquiries.countByStatus(InquiryStatus.NEW));
    }

    @Transactional
    public InquiryResponse setStatus(Long id, InquiryStatus status) {
        Inquiry inquiry = find(id);
        inquiry.setStatus(status, clock.instant());
        return InquiryResponse.of(inquiry);
    }

    @Transactional
    public void delete(Long id) {
        inquiries.delete(find(id));
    }

    private Inquiry find(Long id) {
        return inquiries.findById(id).orElseThrow(() -> ApiException.notFound("NOT_FOUND", "Not found"));
    }

    /** "+91 98765 43210", "098765-43210" or Gujarati / Hindi digits → "9876543210". */
    static String normalizeMobile(String input) {
        StringBuilder digits = new StringBuilder();
        input.chars().filter(Character::isDigit).forEach(c -> digits.append(Character.digit(c, 10)));
        String mobile = digits.toString();
        if (mobile.length() == 12 && mobile.startsWith("91")) {
            mobile = mobile.substring(2);
        } else if (mobile.length() == 11 && mobile.startsWith("0")) {
            mobile = mobile.substring(1);
        }
        if (!INDIAN_MOBILE.matcher(mobile).matches()) {
            throw ApiException.badRequest("BAD_MOBILE", "Not a 10-digit Indian mobile number");
        }
        return mobile;
    }
}
