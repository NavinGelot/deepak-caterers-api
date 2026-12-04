package com.deepakcaterers.api.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PdfApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    @MockitoBean HtmlToPdf htmlToPdf;
    String token;
    long orderId;

    /** What Gotenberg would return: here a PDF with {@code pages} blank pages. */
    static byte[] blankPdf(int pages) throws Exception {
        try (PDDocument d = new PDDocument()) {
            for (int i = 0; i < pages; i++) d.addPage(new PDPage());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            d.save(out);
            return out.toByteArray();
        }
    }

    static int pages(byte[] pdf) throws Exception {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return d.getNumberOfPages();
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        String dishes = body(call(get("/api/v1/items")));
        long tea = ((Number) JsonPath.<List<Object>>read(dishes, "$[?(@.nameEn == 'Tea-Coffee')].id").getFirst()).longValue();
        String order = body(call(post("/api/v1/orders").content("""
            {"partyName":"Mewada Lalitbhai","invocation":"શ્રી ગણેશાય નમઃ",
             "gu":{"partyName":"મેવાડા લલીતભાઈ"},"hi":{"partyName":"मेवाड़ा ललितभाई"},
             "functions":[{"date":"2027-02-14","persons":250,"sections":[{"categoryId":null,"lines":[{"itemId":%d}]}]}]}"""
                .formatted(tea))));
        orderId = ((Number) JsonPath.read(order, "$.id")).longValue();
        Mockito.reset(htmlToPdf);
        when(htmlToPdf.print(any())).thenReturn(blankPdf(1));
    }

    @Test
    @SuppressWarnings("unchecked")
    void makesFrontPlusMenuPlusBackAndKeepsIt() throws Exception {
        var res = call(post("/api/v1/orders/" + orderId + "/pdf").param("lang", "gu"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("DeepakCaterers_Mewada_Lalitbhai_14-02-2027_gu.pdf")))
                .andReturn().getResponse();
        assertThat(pages(res.getContentAsByteArray())).isEqualTo(3 + 1 + 2);

        // what was sent to the printing service
        ArgumentCaptor<Map<String, byte[]>> files = ArgumentCaptor.forClass(Map.class);
        Mockito.verify(htmlToPdf).print(files.capture());
        String html = new String(files.getValue().get("index.html"), StandardCharsets.UTF_8);
        assertThat(html).contains("મેવાડા લલીતભાઈ", "તા.14-02-2027", "250 માણસો", "ચા-કોફી").doesNotContain("__MENU_DATA__");
        assertThat(files.getValue()).containsKeys("fonts.css", "hind-vadodara-gujarati-600-normal.woff2", "hind-devanagari-700-normal.woff2");

        String history = body(call(get("/api/v1/orders/" + orderId + "/pdfs")));
        assertThat(JsonPath.<List<String>>read(history, "$[*].language")).containsExactly("gu");
        assertThat((String) JsonPath.read(history, "$[0].createdByName")).isNotBlank();
        long pdfId = ((Number) JsonPath.read(history, "$[0].id")).longValue();

        byte[] again = call(get("/api/v1/orders/" + orderId + "/pdfs/" + pdfId)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(pages(again)).isEqualTo(6);
        Mockito.verify(htmlToPdf, Mockito.times(1)).print(any()); // re-download doesn't print again
    }

    @Test
    @SuppressWarnings("unchecked")
    void hindiUsesHindiWordsAndName() throws Exception {
        call(post("/api/v1/orders/" + orderId + "/pdf").param("lang", "hi")).andExpect(status().isOk());
        ArgumentCaptor<Map<String, byte[]>> files = ArgumentCaptor.forClass(Map.class);
        Mockito.verify(htmlToPdf).print(files.capture());
        String html = new String(files.getValue().get("index.html"), StandardCharsets.UTF_8);
        assertThat(html).contains("मेवाड़ा ललितभाई", "दि.14-02-2027", "250 व्यक्ति", "श्री गणेशाय नमः");
    }

    @Test
    void errors() throws Exception {
        call(post("/api/v1/orders/" + orderId + "/pdf").param("lang", "fr"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_LANGUAGE"));
        call(post("/api/v1/orders/999999/pdf").param("lang", "gu")).andExpect(status().isNotFound());
        call(get("/api/v1/orders/" + orderId + "/pdfs/999999"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PDF_NOT_FOUND"));

        when(htmlToPdf.print(any())).thenThrow(new HtmlToPdf.PdfServiceUnavailable("down", null));
        call(post("/api/v1/orders/" + orderId + "/pdf").param("lang", "gu"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("PDF_SERVICE_UNAVAILABLE"));
        assertThat(JsonPath.<List<Object>>read(body(call(get("/api/v1/orders/" + orderId + "/pdfs"))), "$")).isEmpty();

        mvc.perform(post("/api/v1/orders/" + orderId + "/pdf").param("lang", "gu")).andExpect(status().isUnauthorized());
    }

    @Test
    void scriptInDataCannotBreakThePage() throws Exception {
        var renderer = new MenuPagesRenderer(htmlToPdf);
        String html = renderer.html(new MenuPrint("gu", "", new MenuPrint.Party("</script><b>x", "", ""), List.of()));
        assertThat(html).doesNotContain("</script><b>x").contains("<\\/script><b>x");
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }
}
