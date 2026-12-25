package com.deepakcaterers.api.inquiry;

import com.deepakcaterers.api.inquiry.InquiryDtos.InquiryResponse;
import com.deepakcaterers.api.inquiry.InquiryDtos.NewCount;
import com.deepakcaterers.api.inquiry.InquiryDtos.StatusRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The Inquiries page (after login). */
@RestController
@RequestMapping("/api/v1/inquiries")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryService service;

    /** Newest first. */
    @GetMapping
    public List<InquiryResponse> list(@RequestParam(required = false) InquiryStatus status) {
        return service.list(status);
    }

    /** For the number in the menu. */
    @GetMapping("/new-count")
    public NewCount newCount() {
        return service.newCount();
    }

    @PutMapping("/{id}/status")
    public InquiryResponse setStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        return service.setStatus(id, req.status());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
