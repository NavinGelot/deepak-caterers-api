package com.deepakcaterers.api.pdf;

import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/v1/orders/{id}/pdf?lang=gu   make a new PDF of the saved order (kept in the history)
 * GET  /api/v1/orders/{id}/pdfs          PDFs made for this order, newest first
 * GET  /api/v1/orders/{id}/pdfs/{pdfId}  download one of them again, exactly as it was
 * GET  /api/v1/orders/{id}/kitchen-sheet?lang=gu  kitchen sheet (not kept)
 */
@RestController
@RequestMapping("/api/v1/orders/{orderId}")
@RequiredArgsConstructor
public class PdfController {

    private final PdfService service;
    private final KitchenSheetService kitchen;

    /** Kitchen sheet PDF (dishes + raw materials per function, total). Not kept. */
    @GetMapping("/kitchen-sheet")
    public ResponseEntity<byte[]> kitchenSheet(@PathVariable Long orderId, @RequestParam(defaultValue = "gu") String lang) {
        KitchenSheetService.File f = kitchen.make(orderId, PdfLanguage.of(lang));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(f.fileName(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Content-Disposition")
                .body(f.content());
    }

    @PostMapping("/pdf")
    public ResponseEntity<byte[]> generate(@PathVariable Long orderId, @RequestParam String lang,
                                           @AuthenticationPrincipal Jwt jwt) {
        return file(service.generate(orderId, PdfLanguage.of(lang), Long.valueOf(jwt.getSubject())));
    }

    @GetMapping("/pdfs")
    public List<GeneratedPdfRepository.Info> history(@PathVariable Long orderId) {
        return service.history(orderId);
    }

    @GetMapping("/pdfs/{pdfId}")
    public ResponseEntity<byte[]> download(@PathVariable Long orderId, @PathVariable Long pdfId) {
        return file(service.download(orderId, pdfId));
    }

    private static ResponseEntity<byte[]> file(PdfService.PdfFile f) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(f.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Pdf-Id", String.valueOf(f.id()))
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Content-Disposition, X-Pdf-Id")
                .body(f.content());
    }
}
