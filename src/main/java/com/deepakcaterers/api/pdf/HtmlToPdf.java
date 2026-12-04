package com.deepakcaterers.api.pdf;

import java.util.Map;

/** Prints an HTML page (plus its fonts / images) to PDF. */
public interface HtmlToPdf {

    /**
     * @param files file name → content; must contain {@code index.html}
     * @return the PDF
     * @throws PdfServiceUnavailable when the printing service can't be reached
     */
    byte[] print(Map<String, byte[]> files);

    class PdfServiceUnavailable extends RuntimeException {
        public PdfServiceUnavailable(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
