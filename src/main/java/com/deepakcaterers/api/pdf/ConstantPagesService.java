package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.pdf.ConstantPageSet.Position;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The pages before (FRONT) and after (BACK) the menu in every customer PDF. Uploading a PDF adds a
 * new version and uses it from then on; earlier versions stay, so old PDFs re-download unchanged.
 */
@Service
@RequiredArgsConstructor
public class ConstantPagesService {

    static final int MAX_PAGES = 20;
    /** A4 is 595 × 842 points; a few points either way is still A4. */
    private static final float A4_TOLERANCE = 6f;

    private final ConstantPageSetRepository repository;
    private final GeneratedPdfRepository generated;
    /** id/page → PNG (versions never change, so this never goes stale) */
    private final Map<String, byte[]> thumbnails = new ConcurrentHashMap<>();

    public record Version(Long id, Position position, String fileName, int pageCount, int sizeBytes, boolean active,
                          java.time.Instant uploadedAt, String uploadedByName, long usedByPdfs) {
        static Version of(ConstantPageSetRepository.Info i) {
            return new Version(i.id(), i.position(), i.fileName(), i.pageCount(), i.sizeBytes(), i.active(),
                    i.uploadedAt(), i.uploadedByName(), i.usedByPdfs());
        }
    }

    /** Result of an upload; {@code notA4Pages} lists pages (1-based) that are not A4 portrait. */
    public record UploadResult(Version version, List<Integer> notA4Pages) {
    }

    @Transactional(readOnly = true)
    public List<Version> versions() {
        return repository.versions().stream().map(Version::of).toList();
    }

    @Transactional
    public UploadResult upload(Position position, String fileName, byte[] content, Long userId) {
        if (content == null || content.length == 0) throw ApiException.badRequest("FILE_EMPTY", "Choose a PDF file");
        List<Integer> notA4;
        int pages;
        try (PDDocument d = Loader.loadPDF(content)) {
            if (d.isEncrypted()) throw ApiException.badRequest("PDF_PROTECTED", "The PDF is password-protected");
            pages = d.getNumberOfPages();
            if (pages == 0) throw ApiException.badRequest("PDF_EMPTY", "The PDF has no pages");
            if (pages > MAX_PAGES) throw ApiException.badRequest("PDF_TOO_MANY_PAGES", "At most " + MAX_PAGES + " pages");
            notA4 = new java.util.ArrayList<>();
            for (int i = 0; i < pages; i++) if (!isA4Portrait(d.getPage(i))) notA4.add(i + 1);
        } catch (IOException e) {
            throw ApiException.badRequest("NOT_A_PDF", "This file is not a PDF that can be read");
        }

        repository.deactivate(position);
        repository.flush();
        ConstantPageSet set = new ConstantPageSet();
        set.setPosition(position);
        set.setFileName(cleanName(fileName));
        set.setPageCount(pages);
        set.setContent(content);
        set.setActive(true);
        set.setUploadedBy(userId);
        repository.saveAndFlush(set);
        return new UploadResult(find(set.getId()), notA4);
    }

    /** Use an earlier version again. */
    @Transactional
    public Version activate(Long id) {
        ConstantPageSet set = entity(id);
        if (!set.isActive()) {
            repository.deactivate(set.getPosition());
            repository.flush();
            set.setActive(true);
            repository.saveAndFlush(set);
        }
        return find(id);
    }

    /** Only a version that is not in use and was never used for a customer PDF can be deleted. */
    @Transactional
    public void delete(Long id) {
        ConstantPageSet set = entity(id);
        if (set.isActive()) throw ApiException.conflict("PAGES_IN_USE", "These pages are in use – use another version first");
        if (generated.existsByFrontIdOrBackId(id, id)) {
            throw ApiException.conflict("PAGES_USED_BY_PDFS", "PDFs already sent use these pages, so they are kept");
        }
        repository.delete(set);
    }

    @Transactional(readOnly = true)
    public ConstantPageSet file(Long id) {
        return entity(id);
    }

    /** Small picture of one page (1-based) for the Admin screen. */
    @Transactional(readOnly = true)
    public byte[] thumbnail(Long id, int page) {
        return thumbnails.computeIfAbsent(id + "/" + page, k -> {
            ConstantPageSet set = entity(id);
            if (page < 1 || page > set.getPageCount()) throw ApiException.notFound("PAGE_NOT_FOUND", "No such page");
            try (PDDocument d = Loader.loadPDF(set.getContent())) {
                BufferedImage img = new PDFRenderer(d).renderImageWithDPI(page - 1, 40, ImageType.RGB);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageIO.write(img, "png", out);
                return out.toByteArray();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    // ---------------------------------------------------------------- helpers

    private Version find(Long id) {
        return versions().stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
    }

    private ConstantPageSet entity(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("PAGES_NOT_FOUND", "Pages not found"));
    }

    static boolean isA4Portrait(PDPage page) {
        PDRectangle box = page.getCropBox();
        boolean rotated = page.getRotation() % 180 != 0;
        float w = rotated ? box.getHeight() : box.getWidth();
        float h = rotated ? box.getWidth() : box.getHeight();
        return Math.abs(w - PDRectangle.A4.getWidth()) <= A4_TOLERANCE && Math.abs(h - PDRectangle.A4.getHeight()) <= A4_TOLERANCE;
    }

    private static String cleanName(String name) {
        String n = name == null || name.isBlank() ? "pages.pdf" : name.replaceAll("[\\\\/]", "_").trim();
        return n.length() > 200 ? n.substring(n.length() - 200) : n;
    }
}
