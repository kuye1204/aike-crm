package com.aike.crm.gmail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("gmailtest")
class GmailIntegrationTest {

    private static final String ADMIN = "it_admin";
    private static final String ADMIN_PW = System.getenv("TEST_ADMIN_PASSWORD");
    private static final String EMPLOYEE = "it_employee";
    private static final String EMPLOYEE_PW = System.getenv("TEST_EMPLOYEE_PASSWORD");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM gmail_sync_log");
        jdbc.update("DELETE FROM gmail_account");
        jdbc.update("DELETE FROM gmail_oauth_state");
        jdbc.update("DELETE FROM crm_email_event");
        jdbc.update("DELETE FROM crm_customer_stage_event WHERE customer_id IN (SELECT id FROM customer WHERE business_type='B2B')");
        jdbc.update("DELETE FROM crm_customer_merge");
        jdbc.update("DELETE FROM follow_record WHERE customer_id IN (SELECT id FROM customer WHERE business_type='B2B')");
        jdbc.update("DELETE FROM customer WHERE business_type='B2B'");
    }

    private String token(String username, String password) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("token").asText();
    }

    private JsonNode postJson(String path, String token, String body) throws Exception {
        String response = mvc.perform(post(path)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    private long createCustomer(String token, String name, String email) throws Exception {
        JsonNode response = postJson("/api/b2b/customers", token, """
                {"customerName":"%s","country":"Germany","email":"%s","source":"mock","externalSource":"mock","externalId":"%s"}
                """.formatted(name, email, email));
        assertEquals(200, response.path("code").asInt(), response.toString());
        return response.path("data").path("id").asLong();
    }

    @Test
    void anonymousCannotReadGmailStatus() throws Exception {
        mvc.perform(get("/api/gmail/status")).andExpect(status().isUnauthorized());
    }

    @Test
    void oauthCallbackFailureUsesEncodedAsciiRedirect() throws Exception {
        var result = mvc.perform(get("/api/gmail/oauth/callback").param("state", "invalid-state"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String location = result.getResponse().getRedirectedUrl();
        assertNotNull(location);
        assertFalse(location.contains(" "));
        assertFalse(location.contains("授权"));
        assertTrue(location.contains("gmail_error=oauth_state_invalid"));
    }

    @Test
    void employeeCanReadSummaryButCannotSync() throws Exception {
        String employee = token(EMPLOYEE, EMPLOYEE_PW);
        mvc.perform(get("/api/gmail/status").header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mock").value(true));
        mvc.perform(post("/api/gmail/sync").header("Authorization", "Bearer " + employee))
                .andExpect(status().isForbidden());
    }

    @Test
    void mockConnectSyncIsIdempotentAndDoesNotClaimDelivered() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        long buyer1 = createCustomer(admin, "Mock Buyer One GmbH", "buyer1@example.test");
        long buyer2 = createCustomer(admin, "Mock Buyer Two GmbH", "buyer2@example.test");
        JsonNode connect = postJson("/api/gmail/mock/connect", admin, "{}");
        assertEquals(200, connect.path("code").asInt(), connect.toString());
        assertTrue(connect.path("data").path("connected").asBoolean());

        JsonNode first = postJson("/api/gmail/sync", admin, "{}");
        assertEquals(200, first.path("code").asInt(), first.toString());
        assertEquals(5, first.path("data").path("fetched").asInt());
        assertEquals(5, first.path("data").path("inserted").asInt());
        assertEquals(1, first.path("data").path("needsReview").asInt());

        JsonNode second = postJson("/api/gmail/sync", admin, "{}");
        assertEquals(0, second.path("data").path("inserted").asInt());
        assertEquals(0, second.path("data").path("fetched").asInt());

        JsonNode events = json.readTree(mvc.perform(get("/api/gmail/events?page=1&size=20")
                        .header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString());
        var records = events.path("data").path("records");
        assertEquals(5, records.size(), events.toString());
        boolean hasBounce = false;
        boolean hasReply = false;
        long unmatchedId = 0;
        for (JsonNode event : records) {
            assertFalse("DELIVERED".equals(event.path("emailStatus").asText()));
            if ("BOUNCED".equals(event.path("emailStatus").asText())) hasBounce = true;
            if ("REPLIED".equals(event.path("emailStatus").asText())) hasReply = true;
            if (event.path("needsReview").asBoolean() && "INBOUND".equals(event.path("eventType").asText())) {
                unmatchedId = event.path("id").asLong();
            }
        }
        assertTrue(hasBounce);
        assertTrue(hasReply);
        assertTrue(unmatchedId > 0);

        JsonNode linked = postJson("/api/gmail/events/" + unmatchedId + "/link", admin,
                "{\"customerId\":" + buyer1 + "}");
        assertEquals(200, linked.path("code").asInt(), linked.toString());
        assertFalse(linked.path("data").path("needsReview").asBoolean());
        JsonNode buyerAfterLink = json.readTree(mvc.perform(get("/api/b2b/customers/" + buyer1)
                        .header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString());
        assertEquals("REPLIED", buyerAfterLink.path("data").path("emailStatus").asText());
        assertTrue(buyer2 > 0);
    }

    @Test
    void disconnectStopsFurtherSync() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        createCustomer(admin, "Mock Buyer One GmbH", "buyer1@example.test");
        postJson("/api/gmail/mock/connect", admin, "{}");
        postJson("/api/gmail/sync", admin, "{}");
        postJson("/api/gmail/disconnect", admin, "{}");
        assertNull(jdbc.queryForObject("SELECT encrypted_access_token FROM gmail_account ORDER BY id DESC LIMIT 1", String.class));
        assertNull(jdbc.queryForObject("SELECT encrypted_refresh_token FROM gmail_account ORDER BY id DESC LIMIT 1", String.class));
        assertNull(jdbc.queryForObject("SELECT history_id FROM gmail_account ORDER BY id DESC LIMIT 1", String.class));
        JsonNode after = postJson("/api/gmail/sync", admin, "{}");
        assertEquals(400, after.path("code").asInt(), after.toString());

        postJson("/api/gmail/mock/connect", admin, "{}");
        JsonNode reconnected = postJson("/api/gmail/sync", admin, "{}");
        assertEquals(5, reconnected.path("data").path("fetched").asInt(), reconnected.toString());
        assertEquals(0, reconnected.path("data").path("inserted").asInt(), reconnected.toString());
    }

    @Test
    void statusDoesNotExposeTokens() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        postJson("/api/gmail/mock/connect", admin, "{}");
        String body = mvc.perform(get("/api/gmail/status").header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString();
        assertFalse(body.toLowerCase().contains("token"));
        assertFalse(body.contains("mock-access-token"));
    }
}

