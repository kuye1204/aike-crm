package com.aike.crm.gmail;

import com.aike.crm.gmail.client.GmailApiException;
import com.aike.crm.gmail.client.GmailBatch;
import com.aike.crm.gmail.client.GmailClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("gmailtest")
class GmailApiFailureTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @MockBean private GmailClient gmailClient;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM gmail_sync_log");
        jdbc.update("DELETE FROM gmail_account");
        jdbc.update("DELETE FROM gmail_oauth_state");
        when(gmailClient.labelId(anyString(), eq("AIKE-B2B"))).thenReturn("Label_AIKE_B2B");
    }

    private String admin() throws Exception {
        String body = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"it_admin\",\"password\":\"" + System.getenv("TEST_ADMIN_PASSWORD") + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("token").asText();
    }

    private JsonNode postApi(String path, String token) throws Exception {
        String body = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    @Test
    void rateLimitInvalidGrantAndHistoryResetAreHandled() throws Exception {
        String admin = admin();
        assertEquals(200, postApi("/api/gmail/mock/connect", admin).path("code").asInt());

        doThrow(new GmailApiException(429, "rate_limited", "rate limit", true, false))
                .doThrow(new GmailApiException(401, "invalid_grant", "invalid grant", false, false))
                .doThrow(new GmailApiException(404, "history_expired", "history expired", false, true))
                .doReturn(new GmailBatch(java.util.List.of(), "history-2", true))
                .when(gmailClient).fetch(anyString(), anyString(), isNull(), anyInt());

        JsonNode limited = postApi("/api/gmail/sync", admin);
        assertEquals(502, limited.path("code").asInt(), limited.toString());

        JsonNode invalid = postApi("/api/gmail/sync", admin);
        assertEquals(401, invalid.path("code").asInt(), invalid.toString());
        assertEquals("REAUTH_REQUIRED", jdbc.queryForObject("SELECT status FROM gmail_account ORDER BY id DESC LIMIT 1", String.class));

        // Reconnect resets the account; expired history falls back to the configured label only.
        assertEquals(200, postApi("/api/gmail/mock/connect", admin).path("code").asInt());
        JsonNode recovered = postApi("/api/gmail/sync", admin);
        assertEquals(200, recovered.path("code").asInt(), recovered.toString());
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM gmail_sync_log", Integer.class) >= 3);
    }
}

