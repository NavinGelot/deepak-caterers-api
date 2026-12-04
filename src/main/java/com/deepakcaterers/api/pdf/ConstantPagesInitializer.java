package com.deepakcaterers.api.pdf;

import com.deepakcaterers.api.pdf.ConstantPageSet.Position;
import java.io.IOException;
import java.io.InputStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * First start: stores the fixed pages taken from the sample PDF (pages 1–3 and 10–11),
 * shipped in the app as pdf/front.pdf and pdf/back.pdf. After that it does nothing.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ConstantPagesInitializer implements ApplicationRunner {

    private final ConstantPageSetRepository repository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws IOException {
        seed(Position.FRONT, "front.pdf");
        seed(Position.BACK, "back.pdf");
    }

    private void seed(Position position, String file) throws IOException {
        if (repository.existsByPosition(position)) return;
        byte[] content;
        try (InputStream in = getClass().getResourceAsStream("/pdf/" + file)) {
            content = in.readAllBytes();
        }
        ConstantPageSet set = new ConstantPageSet();
        set.setPosition(position);
        set.setFileName(file);
        set.setPageCount(pageCount(content));
        set.setContent(content);
        set.setActive(true);
        repository.save(set);
        log.info("Stored the original {} pages ({} pages).", position, set.getPageCount());
    }

    static int pageCount(byte[] pdf) throws IOException {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return d.getNumberOfPages();
        }
    }
}
