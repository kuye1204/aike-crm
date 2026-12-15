package com.aike.crm.b2b;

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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("b2btest")
class B2bCustomerIntegrationTest {

    private static final String ADMIN = "it_admin";
    private static final String ADMIN_PW = System.getenv("TEST_ADMIN_PASSWORD");
    private static final String EMPLOYEE = "it_employee";
    private static final String EMPLOYEE_PW = System.getenv("TEST_EMPLOYEE_PASSWORD");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void cleanB2bData() {
        jdbc.update("DELETE FROM crm_customer_merge");
        jdbc.update("DELETE FROM crm_customer_stage_event WHERE customer_id IN (SELECT id FROM customer WHERE business_type = 'B2B')");
        jdbc.update("DELETE FROM crm_email_event WHERE customer_id IN (SELECT id FROM customer WHERE business_type = 'B2B')");
        jdbc.update("DELETE FROM follow_record WHERE customer_id IN (SELECT id FROM customer WHERE business_type = 'B2B')");
        jdbc.update("DELETE FROM customer WHERE business_type = 'B2B'");
    }

    private String token(String username, String password) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("token").asText();
    }

    private JsonNode postJson(String path, String body, String bearer) throws Exception {
        String response = mvc.perform(post(path)
                        .header("Authorization", "Bearer " + bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    private long createCustomer(String bearer, String company, String country, String email, String source, String externalId) throws Exception {
        JsonNode body = postJson("/api/b2b/customers", """
                {"customerName":"%s","country":"%s","email":"%s","source":"%s",
                 "externalSource":"%s","externalId":"%s","contactName":"Buyer",
                 "phone":"+49 30 123456","publicContactChannel":"contact form"}
                """.formatted(company, country, email, source, source, externalId), bearer);
        assertEquals(200, body.path("code").asInt(), body.toString());
        return body.path("data").path("id").asLong();
    }

    @Test
    void anonymousCannotReadB2bCustomers() throws Exception {
        mvc.perform(get("/api/b2b/customers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void employeeCanUseBusinessApiButCannotMerge() throws Exception {
        String employee = token(EMPLOYEE, EMPLOYEE_PW);
        mvc.perform(get("/api/b2b/customers").header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk());
        mvc.perform(post("/api/b2b/customers/1/merge")
                        .header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetId\":2,\"confirm\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void externalIdentityIsIdempotentAndMissingEmailIsAllowed() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        long first = createCustomer(admin, "Example B2B GmbH", "Germany", "buyer@example.test", "manual", "EXT-001");
        long second = createCustomer(admin, "Example B2B GmbH", "Germany", "buyer@example.test", "manual", "EXT-001");
        assertEquals(first, second);
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM customer WHERE external_id='EXT-001'", Integer.class);
        assertEquals(1, count);

        JsonNode missingEmail = postJson("/api/b2b/customers", """
                {"customerName":"No Mail Ltd","country":"United Kingdom","contactName":"Buyer"}
                """, admin);
        assertEquals("NOT_CONTACTED", missingEmail.path("data").path("emailStatus").asText());
    }

    @Test
    void duplicateCheckNeverAutoMergesSameNameDifferentCompany() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        long de = createCustomer(admin, "Acme GmbH", "Germany", "de@acme.test", "manual", "ACME-DE");
        long us = createCustomer(admin, "Acme Inc", "United States", "us@acme.test", "manual", "ACME-US");
        JsonNode candidates = json.readTree(mvc.perform(get("/api/b2b/customers/duplicates")
                        .header("Authorization", "Bearer " + admin)
                        .param("companyName", "Acme GmbH")
                        .param("excludeId", String.valueOf(de)))
                .andReturn().getResponse().getContentAsString());
        assertTrue(candidates.path("data").isArray());
        assertTrue(candidates.path("data").size() >= 1);
        assertEquals(2, jdbc.queryForObject(
                "SELECT COUNT(*) FROM customer WHERE business_type='B2B' AND normalized_company='acme'", Integer.class));
        assertNull(jdbc.queryForObject("SELECT merged_into_id FROM customer WHERE id=?", Long.class, de));
        assertTrue(us > 0);
    }

    @Test
    void employeeCannotUseDomesticEndpointToMutateB2b() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        String employee = token(EMPLOYEE, EMPLOYEE_PW);
        long source = createCustomer(admin, "Guard Source GmbH", "Germany", "guard-source@example.test", "manual", "GUARD-S");
        long target = createCustomer(admin, "Guard Target GmbH", "Germany", "guard-target@example.test", "manual", "GUARD-T");

        var update = put("/api/customers/" + source)
                .header("Authorization", "Bearer " + employee)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"customerName":"Hijacked","businessType":"B2C","emailStatus":"DELIVERED",
                         "mergedIntoId":%d}
                        """.formatted(target));
        JsonNode updateBody = json.readTree(mvc.perform(update).andReturn().getResponse().getContentAsString());
        assertEquals(404, updateBody.path("code").asInt(), updateBody.toString());
        assertEquals("B2B", jdbc.queryForObject("SELECT business_type FROM customer WHERE id=?", String.class, source));
        assertEquals("NOT_CONTACTED", jdbc.queryForObject("SELECT email_status FROM customer WHERE id=?", String.class, source));
        assertNull(jdbc.queryForObject("SELECT merged_into_id FROM customer WHERE id=?", Long.class, source));

        JsonNode getBody = json.readTree(mvc.perform(get("/api/customers/" + source)
                        .header("Authorization", "Bearer " + employee))
                .andReturn().getResponse().getContentAsString());
        assertEquals(404, getBody.path("code").asInt(), getBody.toString());
        JsonNode deleteBody = json.readTree(mvc.perform(delete("/api/customers/" + source)
                        .header("Authorization", "Bearer " + employee))
                .andReturn().getResponse().getContentAsString());
        assertEquals(404, deleteBody.path("code").asInt(), deleteBody.toString());
    }

    @Test
    void chineseCompanyAndInternationalPhoneArePreserved() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        long id = createCustomer(admin, "艾氪科技有限公司", "Germany", "", "manual", "CN-001");
        String company = jdbc.queryForObject("SELECT customer_name FROM customer WHERE id=?", String.class, id);
        String phone = jdbc.queryForObject("SELECT phone FROM customer WHERE id=?", String.class, id);
        assertEquals("艾氪科技有限公司", company);
        assertEquals("+49 30 123456", phone);
    }

    @Test
    void bounceAndReplyUpdateEmailStatusWithoutClaimingDelivered() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        long id = createCustomer(admin, "Bounce Test GmbH", "Germany", "bounce@example.test", "gmail", "MAIL-1");
        JsonNode bounced = postJson("/api/b2b/customers/" + id + "/email-events", """
                {"externalSource":"gmail","externalMessageId":"M-1","direction":"OUTBOUND",
                 "status":"BOUNCED","occurredAt":"2026-11-29T10:00:00"}
                """, admin);
        assertEquals("BOUNCED", bounced.path("data").path("emailStatus").asText());
        assertEquals("BOUNCED", jdbc.queryForObject("SELECT email_status FROM customer WHERE id=?", String.class, id));

        JsonNode replied = postJson("/api/b2b/customers/" + id + "/email-events", """
                {"externalSource":"gmail","externalMessageId":"M-2","direction":"INBOUND",
                 "status":"REPLIED","occurredAt":"2026-11-29T11:00:00"}
                """, admin);
        assertEquals("REPLIED", replied.path("data").path("emailStatus").asText());
        JsonNode lateOldEvent = postJson("/api/b2b/customers/" + id + "/email-events", """
                {"externalSource":"gmail","externalMessageId":"M-OLD","direction":"OUTBOUND",
                 "status":"SENT","occurredAt":"2026-11-29T09:00:00"}
                """, admin);
        assertEquals("SENT", lateOldEvent.path("data").path("emailStatus").asText());
        assertEquals("REPLIED", jdbc.queryForObject("SELECT email_status FROM customer WHERE id=?", String.class, id));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM crm_email_event WHERE customer_id=? AND email_status='DELIVERED'", Integer.class, id));
    }

    @Test
    void followUpAndStageAuditAreRecorded() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        long id = createCustomer(admin, "Follow Test GmbH", "Germany", "follow@example.test", "manual", "FOLLOW-1");
        postJson("/api/b2b/customers/" + id + "/follow-ups", """
                {"content":"Synthetic follow-up","result":"Waiting","operatorName":"DK",
                 "nextFollowTime":"2020-01-01T09:00:00"}
                """, admin);
        mvc.perform(patch("/api/b2b/customers/" + id + "/stage")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\":\"CONTACTED\",\"ownerName\":\"DK\",\"note\":\"synthetic\"}"))
                .andExpect(status().isOk());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM crm_customer_stage_event WHERE customer_id=?", Integer.class, id));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM follow_record WHERE customer_id=?", Integer.class, id));
    }

    @Test
    void adminMergeMovesHistoryAndMarksSource() throws Exception {
        String admin = token(ADMIN, ADMIN_PW);
        long source = createCustomer(admin, "Merge Source GmbH", "Germany", "source@example.test", "manual", "MERGE-S");
        long target = createCustomer(admin, "Merge Target GmbH", "Germany", "target@example.test", "manual", "MERGE-T");
        postJson("/api/b2b/customers/" + source + "/email-events", """
                {"externalSource":"gmail","externalMessageId":"MERGE-MAIL","direction":"OUTBOUND",
                 "status":"SENT","occurredAt":"2026-11-29T10:00:00"}
                """, admin);
        JsonNode merged = postJson("/api/b2b/customers/" + source + "/merge",
                "{\"targetId\":" + target + ",\"confirm\":true,\"note\":\"synthetic merge\"}", admin);
        assertEquals(200, merged.path("code").asInt());
        assertEquals(target, jdbc.queryForObject("SELECT merged_into_id FROM customer WHERE id=?", Long.class, source));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM crm_email_event WHERE customer_id=?", Integer.class, target));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM crm_customer_merge WHERE source_id=?", Integer.class, source));

        JsonNode reimport = postJson("/api/b2b/customers", """
                {"customerName":"Merge Source GmbH","country":"Germany","email":"source@example.test",
                 "source":"manual","externalSource":"manual","externalId":"MERGE-S"}
                """, admin);
        assertEquals(target, reimport.path("data").path("id").asLong());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM customer WHERE external_id='MERGE-S'", Integer.class));
    }
}
