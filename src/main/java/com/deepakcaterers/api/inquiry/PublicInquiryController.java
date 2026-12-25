package com.deepakcaterers.api.inquiry;

import com.deepakcaterers.api.inquiry.InquiryDtos.InquiryRequest;
import com.deepakcaterers.api.inquiry.InquiryDtos.PublicOccasion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** For the landing page, WITHOUT login (see SecurityConfig). Never return anything private from here. */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
public class PublicInquiryController {

    private final InquiryService service;

    /** Visible function types, for the "What is it for?" list. */
    @GetMapping("/function-types")
    public List<PublicOccasion> occasions() {
        return service.occasions();
    }

    /** 400 BAD_MOBILE, 429 TOO_MANY_INQUIRIES. The remote address is the visitor's: Caddy sets X-Forwarded-For. */
    @PostMapping("/inquiries")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(@Valid @RequestBody InquiryRequest req, HttpServletRequest http) {
        service.submit(req, http.getRemoteAddr());
    }
}
