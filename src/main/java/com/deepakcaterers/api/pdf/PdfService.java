package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.common.ApiException;
import com.deepakcaterers.api.order.OrderDtos.FunctionResponse;
import com.deepakcaterers.api.order.OrderDtos.OrderResponse;
import com.deepakcaterers.api.order.OrderService;
import com.deepakcaterers.api.pdf.ConstantPageSet.Position;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The customer PDF = fixed front pages + menu pages in the chosen language + fixed back pages.
 * Every PDF made is kept (menu pages + which fixed pages) so it can be downloaded again exactly.
 */
@Service
@RequiredArgsConstructor
public class PdfService {

    private final OrderService orders;
    private final MenuPagesRenderer renderer;
    private final ConstantPageSetRepository constantPages;
    private final GeneratedPdfRepository generated;

    public record PdfFile(Long id, String fileName, byte[] content) {
    }

    @Transactional
    public PdfFile generate(Long orderId, PdfLanguage lang, Long userId) {
        OrderResponse order = orders.get(orderId);
        if (order.functions().isEmpty()) {
            throw ApiException.badRequest("ORDER_HAS_NO_FUNCTIONS", "Add a function before making the PDF");
        }
        byte[] menuPages = renderer.render(MenuPrint.of(order, lang));
        ConstantPageSet front = active(Position.FRONT);
        ConstantPageSet back = active(Position.BACK);

        GeneratedPdf pdf = new GeneratedPdf();
        pdf.setOrderId(orderId);
        pdf.setLanguage(lang.code);
        pdf.setOrderVersion(order.version());
        pdf.setFileName(fileName(order, lang));
        pdf.setMenuPages(menuPages);
        pdf.setMenuPageCount(pageCount(menuPages));
        pdf.setFrontId(front.getId());
        pdf.setBackId(back.getId());
        pdf.setCreatedBy(userId);
        generated.save(pdf);
        return new PdfFile(pdf.getId(), pdf.getFileName(), join(front.getContent(), menuPages, back.getContent()));
    }

    @Transactional(readOnly = true)
    public List<GeneratedPdfRepository.Info> history(Long orderId) {
        orders.get(orderId); // 404 when the order doesn't exist
        return generated.history(orderId);
    }

    /** A PDF made earlier, exactly as it was (same menu pages, same fixed pages). */
    @Transactional(readOnly = true)
    public PdfFile download(Long orderId, Long pdfId) {
        GeneratedPdf pdf = generated.findByIdAndOrderId(pdfId, orderId)
                .orElseThrow(() -> ApiException.notFound("PDF_NOT_FOUND", "PDF not found"));
        byte[] front = constantPages.findById(pdf.getFrontId()).orElseThrow().getContent();
        byte[] back = constantPages.findById(pdf.getBackId()).orElseThrow().getContent();
        return new PdfFile(pdf.getId(), pdf.getFileName(), join(front, pdf.getMenuPages(), back));
    }

    // ---------------------------------------------------------------- helpers

    private ConstantPageSet active(Position p) {
        return constantPages.findByPositionAndActiveTrue(p)
                .orElseThrow(() -> new IllegalStateException("No active " + p + " pages"));
    }

    /** DeepakCaterers_<PartyName>_<FirstFunctionDate>_<lang>.pdf, e.g. DeepakCaterers_Mewada_Lalitbhai_14-02-2027_gu.pdf */
    static String fileName(OrderResponse o, PdfLanguage lang) {
        String party = o.partyName() == null ? "" : o.partyName().replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (party.isEmpty()) party = o.orderNo();
        if (party.length() > 60) party = party.substring(0, 60);
        LocalDate first = o.functions().stream().map(FunctionResponse::date).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);
        String date = first == null ? "" : "_" + first.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        return "DeepakCaterers_" + party + date + "_" + lang.code + ".pdf";
    }

    static int pageCount(byte[] pdf) {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return d.getNumberOfPages();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** One file: front + menu + back. Sources stay open until the result is saved. */
    static byte[] join(byte[]... parts) {
        List<PDDocument> open = new ArrayList<>();
        try (PDDocument out = new PDDocument()) {
            PDFMergerUtility merger = new PDFMergerUtility();
            for (byte[] part : parts) {
                PDDocument d = Loader.loadPDF(part);
                open.add(d);
                merger.appendDocument(out, d);
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            out.save(bytes);
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            for (PDDocument d : open) {
                try {
                    d.close();
                } catch (IOException ignored) {
                    // nothing to do
                }
            }
        }
    }
}
