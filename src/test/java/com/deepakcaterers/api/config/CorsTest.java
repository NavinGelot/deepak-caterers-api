package com.deepakcaterers.api.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** The website runs on another domain: only the allowed origin may call the API. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsTest extends PostgresTestSupport {

    static final String SITE = "https://menu.example.test";

    @Autowired MockMvc mvc;

    @Test
    void preflightFromWebsiteIsAllowed() throws Exception {
        mvc.perform(options("/api/v1/orders").header("Origin", SITE)
                        .header("Access-Control-Request-Method", "PUT")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", SITE));
    }

    @Test
    void responseExposesDownloadFileName() throws Exception {
        mvc.perform(post("/api/v1/auth/login").header("Origin", SITE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", SITE))
                .andExpect(header().string("Access-Control-Expose-Headers", "Content-Disposition"));
    }

    @Test
    void otherWebsitesAreRefused() throws Exception {
        mvc.perform(options("/api/v1/orders").header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
