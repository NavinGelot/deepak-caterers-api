package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.pdf.ConstantPageSet.Position;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Pages before (FRONT) and after (BACK) the menu in every PDF.
 * <pre>
 * GET    /                         all versions (newest first), which one is in use
 * POST   /?position=FRONT|BACK     upload a PDF (multipart "file") – becomes the one in use
 * PUT    /{id}/activate            use an earlier version again
 * DELETE /{id}                     delete a version never used for a customer PDF
 * GET    /{id}/file                the PDF
 * GET    /{id}/pages/{n}.png       small picture of page n
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/constant-pages")
@RequiredArgsConstructor
public class ConstantPagesController {

    private final ConstantPagesService service;

    @GetMapping
    public List<ConstantPagesService.Version> versions() {
        return service.versions();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ConstantPagesService.UploadResult upload(@RequestParam String position, @RequestPart("file") MultipartFile file,
                                                    @AuthenticationPrincipal Jwt jwt) throws IOException {
        return service.upload(position(position), file.getOriginalFilename(), file.getBytes(), Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/{id}/activate")
    public ConstantPagesService.Version activate(@PathVariable Long id) {
        return service.activate(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long id) {
        ConstantPageSet set = service.file(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(set.getFileName(), StandardCharsets.UTF_8).build().toString())
                .body(set.getContent());
    }

    @GetMapping("/{id}/pages/{page}.png")
    public ResponseEntity<byte[]> page(@PathVariable Long id, @PathVariable int page) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePrivate())
                .body(service.thumbnail(id, page));
    }

    private static Position position(String p) {
        try {
            return Position.valueOf(p.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("BAD_POSITION", "Position must be FRONT or BACK");
        }
    }
}
