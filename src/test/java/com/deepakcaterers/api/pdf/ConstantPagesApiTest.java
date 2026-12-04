package com.deepakcaterers.api.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConstantPagesApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    @MockitoBean HtmlToPdf htmlToPdf;
    String token;

    static byte[] pdf(PDRectangle... pages) throws Exception {
        try (PDDocument d = new PDDocument()) {
            for (PDRectangle size : pages) d.addPage(new PDPage(size));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            d.save(out);
            return out.toByteArray();
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        when(htmlToPdf.print(any())).thenReturn(pdf(PDRectangle.A4));
    }

    private String versions() throws Exception {
        return body(call(get("/api/v1/constant-pages")));
    }

    private long activeId(String position) throws Exception {
        List<Integer> ids = JsonPath.read(versions(), "$[?(@.position == '" + position + "' && @.active == true)].id");
        assertThat(ids).hasSize(1);
        return ids.getFirst();
    }

    private ResultActions upload(String position, String name, byte[] content) throws Exception {
        return mvc.perform(multipart("/api/v1/constant-pages").file(new MockMultipartFile("file", name, "application/pdf", content))
                .param("position", position).header("Authorization", "Bearer " + token));
    }

    @Test
    void originalsAreThereFromTheStart() throws Exception {
        String v = versions();
        long front = activeId("FRONT");
        assertThat(JsonPath.<List<Integer>>read(v, "$[?(@.id == " + front + ")].pageCount")).containsExactly(3);
        assertThat(JsonPath.<List<Integer>>read(v, "$[?(@.id == " + front + ")].sizeBytes").getFirst()).isGreaterThan(100_000);
        assertThat(JsonPath.<List<Integer>>read(v, "$[?(@.position == 'BACK' && @.active == true)].pageCount")).contains(2);

        byte[] file = call(get("/api/v1/constant-pages/" + front + "/file"))
                .andExpect(header().string("Content-Type", "application/pdf")).andReturn().getResponse().getContentAsByteArray();
        try (PDDocument d = Loader.loadPDF(file)) {
            assertThat(d.getNumberOfPages()).isEqualTo(3);
        }
        call(get("/api/v1/constant-pages/" + front + "/pages/1.png"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/png"));
        call(get("/api/v1/constant-pages/" + front + "/pages/9.png")).andExpect(status().isNotFound());
    }

    @Test
    void uploadReplacesSwitchBackAndOldPdfsStayTheSame() throws Exception {
        long originalBack = activeId("BACK");
        // an order + a PDF made with the original back pages
        String dishes = body(call(get("/api/v1/items")));
        long tea = ((Number) JsonPath.<List<Object>>read(dishes, "$[?(@.nameEn == 'Tea-Coffee')].id").getFirst()).longValue();
        long orderId = ((Number) JsonPath.read(body(call(post("/api/v1/orders").content("""
            {"partyName":"Pages Test","functions":[{"date":"2027-01-01","persons":10,"sections":[{"categoryId":null,"lines":[{"itemId":%d}]}]}]}"""
                .formatted(tea)))), "$.id")).longValue();
        call(post("/api/v1/orders/" + orderId + "/pdf").param("lang", "gu")).andExpect(status().isOk());
        long oldPdf = ((Number) JsonPath.read(body(call(get("/api/v1/orders/" + orderId + "/pdfs"))), "$[0].id")).longValue();

        // new back pages: 4 pages, one of them not A4
        String up = body(upload("BACK", "new-back.pdf", pdf(PDRectangle.A4, PDRectangle.A4, PDRectangle.LETTER, PDRectangle.A4))
                .andExpect(status().isCreated()));
        long newBack = ((Number) JsonPath.read(up, "$.version.id")).longValue();
        assertThat(JsonPath.<List<Integer>>read(up, "$.notA4Pages")).containsExactly(3);
        assertThat((Integer) JsonPath.read(up, "$.version.pageCount")).isEqualTo(4);
        assertThat(activeId("BACK")).isEqualTo(newBack);
        assertThat(activeId("FRONT")).isNotEqualTo(newBack);

        // new PDFs use the new pages: 3 + 1 + 4
        assertThat(pages(call(post("/api/v1/orders/" + orderId + "/pdf").param("lang", "gu")))).isEqualTo(8);
        // the old one still has the original 2 back pages: 3 + 1 + 2
        assertThat(pages(call(get("/api/v1/orders/" + orderId + "/pdfs/" + oldPdf)))).isEqualTo(6);

        // the original is in use by a PDF → can't be deleted; switch back to it
        call(delete("/api/v1/constant-pages/" + originalBack)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAGES_USED_BY_PDFS"));
        call(put("/api/v1/constant-pages/" + originalBack + "/activate")).andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        assertThat(activeId("BACK")).isEqualTo(originalBack);
        // the new one was used by the 8-page PDF → kept too
        call(delete("/api/v1/constant-pages/" + newBack)).andExpect(status().isConflict());

        // a version never used can be deleted, the one in use can't
        long unused = ((Number) JsonPath.read(body(upload("FRONT", "x.pdf", pdf(PDRectangle.A4))), "$.version.id")).longValue();
        call(delete("/api/v1/constant-pages/" + unused)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAGES_IN_USE"));
        long frontBefore = ((Number) JsonPath.<List<Object>>read(versions(), "$[?(@.position == 'FRONT' && @.fileName == 'front.pdf')].id").getFirst()).longValue();
        call(put("/api/v1/constant-pages/" + frontBefore + "/activate")).andExpect(status().isOk());
        call(delete("/api/v1/constant-pages/" + unused)).andExpect(status().isNoContent());
    }

    @Test
    void badUploads() throws Exception {
        upload("FRONT", "a.pdf", "not a pdf".getBytes()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("NOT_A_PDF"));
        upload("FRONT", "a.pdf", new byte[0]).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("FILE_EMPTY"));
        upload("MIDDLE", "a.pdf", pdf(PDRectangle.A4)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_POSITION"));
        PDRectangle[] many = new PDRectangle[21];
        java.util.Arrays.fill(many, PDRectangle.A4);
        upload("FRONT", "a.pdf", pdf(many)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PDF_TOO_MANY_PAGES"));
        mvc.perform(get("/api/v1/constant-pages")).andExpect(status().isUnauthorized());
    }

    private int pages(ResultActions r) throws Exception {
        try (PDDocument d = Loader.loadPDF(r.andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray())) {
            return d.getNumberOfPages();
        }
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON));
    }

    private static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString();
    }
}
