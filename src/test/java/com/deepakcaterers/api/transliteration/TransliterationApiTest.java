package com.deepakcaterers.api.transliteration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deepakcaterers.api.support.PostgresTestSupport;
import com.deepakcaterers.api.transliteration.TransliterationClient.Lang;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransliterationApiTest extends PostgresTestSupport {

    @Autowired MockMvc mvc;
    @MockitoBean TransliterationClient client;
    String token;

    @BeforeEach
    void setUp() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"owner\",\"password\":\"owner-pass-123\"}"))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(body, "$.token");
        when(client.candidates(anyString(), eq(Lang.GU))).thenReturn(List.of());
        when(client.candidates(anyString(), eq(Lang.HI))).thenReturn(List.of());
    }

    @Test
    void wordByWordWithOtherSpellingsKeepingPunctuation() throws Exception {
        when(client.candidates("mewada", Lang.GU)).thenReturn(List.of("મેવાડા", "મેવડા"));
        when(client.candidates("lalitbhai", Lang.GU)).thenReturn(List.of("લલિતભાઈ", "લલીતભાઈ"));
        when(client.candidates("deesa", Lang.GU)).thenReturn(List.of("ડીસા"));
        when(client.candidates("mewada", Lang.HI)).thenReturn(List.of("मेवाड़ा"));
        when(client.candidates("lalitbhai", Lang.HI)).thenReturn(List.of("ललितभाई"));
        when(client.candidates("deesa", Lang.HI)).thenReturn(List.of("डीसा"));

        String res = mvc.perform(get("/api/v1/transliterate").param("text", "Mewada Lalitbhai, Deesa-2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat((String) JsonPath.read(res, "$.gu.text")).isEqualTo("મેવાડા લલિતભાઈ, ડીસા-2");
        assertThat((String) JsonPath.read(res, "$.hi.text")).isEqualTo("मेवाड़ा ललितभाई, डीसा-2");
        assertThat(JsonPath.<List<String>>read(res, "$.gu.words[*].source")).containsExactly("Mewada", "Lalitbhai", "Deesa");
        assertThat(JsonPath.<List<String>>read(res, "$.gu.words[1].options")).containsExactly("લલિતભાઈ", "લલીતભાઈ");
    }

    @Test
    void repeatedWordsAreCached() throws Exception {
        when(client.candidates("rajpath", Lang.GU)).thenReturn(List.of("રાજપથ"));
        for (int i = 0; i < 3; i++) {
            mvc.perform(get("/api/v1/transliterate").param("text", "Rajpath").header("Authorization", "Bearer " + token))
                    .andExpect(jsonPath("$.gu.text").value("રાજપથ"));
        }
        verify(client, times(1)).candidates("rajpath", Lang.GU);
    }

    @Test
    void serviceDownGivesTheTypedTextAndSaysSo() throws Exception {
        mvc.perform(get("/api/v1/transliterate").param("text", "Unknownword").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.gu.text").value("Unknownword"));
    }

    @Test
    void validationAndLogin() throws Exception {
        mvc.perform(get("/api/v1/transliterate").param("text", " ").header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/transliterate").param("text", "x".repeat(251)).header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/transliterate").param("text", "Deesa")).andExpect(status().isUnauthorized());
    }

    @Test
    void parsesGoogleAnswer() {
        assertThat(GoogleInputToolsClient.parse(
                "[\"SUCCESS\",[[\"lalitbhai\",[\"લલિતભાઈ\",\"લલીતભાઈ\",\"લલિતભાઈ\"],[],{\"candidate_type\":[0,0]}]]]"))
                .containsExactly("લલિતભાઈ", "લલીતભાઈ");
        assertThat(GoogleInputToolsClient.parse("[\"FAILED_TO_PARSE_REQUEST_BODY\"]")).isEmpty();
    }
}
