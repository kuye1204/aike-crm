package com.aike.crm.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 隔离环境集成测试：
 * - 启动完整 Spring 上下文（安全过滤链 + MyBatis + 控制器）
 * - 数据源指向 aike_crm_auth_test（见 application-integrationtest.yml）
 * - 使用 tests 专用账户与固定测试密钥，不涉及生产数据
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("integrationtest")
class AuthIntegrationTest {

    private static final String ADMIN = "it_admin";
    private static final String ADMIN_PW = System.getenv("TEST_ADMIN_PASSWORD");
    private static final String EMPLOYEE = "it_employee";
    private static final String EMPLOYEE_PW = System.getenv("TEST_EMPLOYEE_PASSWORD");
    private static final String DISABLED = "it_disabled";
    private static final String DISABLED_PW = System.getenv("TEST_DISABLED_PASSWORD");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private Environment env;
    @Autowired
    private JdbcTemplate jdbc;

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String loginBody(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    private int loginStatus(String username, String password) throws Exception {
        return mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, password)))
                .andReturn().getResponse().getStatus();
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(username, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("token").asText();
    }

    private SecretKey signingKey() {
        String secret = env.getProperty("app.jwt.secret");
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    // ---------- 登录 ----------

    @Test
    void adminCorrectPasswordLoginSucceeds() throws Exception {
        mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(ADMIN, ADMIN_PW)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        assertEquals(401, loginStatus(ADMIN, "definitely-wrong"));
    }

    @Test
    void unknownUserReturns401() throws Exception {
        assertEquals(401, loginStatus("no-such-user", "whatever"));
    }

    @Test
    void disabledAccountReturns401() throws Exception {
        assertEquals(401, loginStatus(DISABLED, DISABLED_PW));
    }

    // ---------- 匿名访问 ----------

    @Test
    void anonymousBusinessApiReturns401Json() throws Exception {
        mvc.perform(get("/api/customers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void anonymousAdminApiReturns401NotForbidden() throws Exception {
        mvc.perform(get("/api/backups"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousMeReturns401() throws Exception {
        mvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    // ---------- JWT 校验 ----------

    @Test
    void expiredTokenReturns401() throws Exception {
        String expired = Jwts.builder()
                .subject("1")
                .claim("username", ADMIN)
                .claim("role", "ADMIN")
                .issuedAt(Date.from(Instant.now().minusSeconds(7200)))
                .expiration(Date.from(Instant.now().minusSeconds(3600)))
                .signWith(signingKey())
                .compact();

        mvc.perform(get("/auth/me").header("Authorization", bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void tamperedTokenReturns401() throws Exception {
        String token = login(EMPLOYEE, EMPLOYEE_PW);
        char last = token.charAt(token.length() - 1);
        String tampered = token.substring(0, token.length() - 1) + (last == 'A' ? 'B' : 'A');

        mvc.perform(get("/auth/me").header("Authorization", bearer(tampered)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithWrongKeyReturns401() throws Exception {
        SecretKey otherKey = Keys.hmacShaKeyFor(
                "a-different-secret-key-0123456789-abcdefghijklmnop".getBytes(StandardCharsets.UTF_8));
        String forged = Jwts.builder()
                .subject("1")
                .claim("username", ADMIN)
                .claim("role", "ADMIN")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(otherKey)
                .compact();

        mvc.perform(get("/auth/me").header("Authorization", bearer(forged)))
                .andExpect(status().isUnauthorized());
    }

    // ---------- RBAC ----------

    @Test
    void employeeForbiddenOnAdminEndpoint() throws Exception {
        String token = login(EMPLOYEE, EMPLOYEE_PW);
        mvc.perform(get("/api/backups").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void adminAllowedOnAdminEndpoint() throws Exception {
        String token = login(ADMIN, ADMIN_PW);
        int status = mvc.perform(get("/api/backups").header("Authorization", bearer(token)))
                .andReturn().getResponse().getStatus();
        assertNotEquals(401, status, "admin should be authenticated");
        assertNotEquals(403, status, "admin must not be denied by the authenticated rule");
    }

    @Test
    void employeeCanAccessBusinessApi() throws Exception {
        String token = login(EMPLOYEE, EMPLOYEE_PW);
        mvc.perform(get("/api/customers").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void adminCanAccessBusinessApi() throws Exception {
        String token = login(ADMIN, ADMIN_PW);
        mvc.perform(get("/api/customers").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    // ---------- /auth/me ----------

    @Test
    void meReturnsRealAuthenticatedUser() throws Exception {
        String token = login(ADMIN, ADMIN_PW);
        mvc.perform(get("/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(1))
                .andExpect(jsonPath("$.data.username").value(ADMIN))
                .andExpect(jsonPath("$.data.realName").value("IT Admin"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
    }

    // ---------- 账户状态 / 角色变更（记录为已知限制） ----------

    @Test
    void disabledAfterLoginExistingTokenStillAccepted() throws Exception {
        String token = login(EMPLOYEE, EMPLOYEE_PW);
        try {
            jdbc.update("UPDATE sys_user SET status = 0 WHERE username = ?", EMPLOYEE);
            int status = mvc.perform(get("/auth/me").header("Authorization", bearer(token)))
                    .andReturn().getResponse().getStatus();
            // 记录已知限制：无状态 JWT 不会因停用而失效
            assertEquals(200, status);
        } finally {
            jdbc.update("UPDATE sys_user SET status = 1 WHERE username = ?", EMPLOYEE);
        }
    }

    @Test
    void roleChangeDoesNotAffectExistingToken() throws Exception {
        String token = login(EMPLOYEE, EMPLOYEE_PW);
        try {
            jdbc.update("UPDATE sys_user SET role = 'ADMIN' WHERE username = ?", EMPLOYEE);
            mvc.perform(get("/auth/me").header("Authorization", bearer(token)))
                    .andExpect(status().isOk())
                    // 旧 token 仍携带签发时的 EMPLOYEE 角色
                    .andExpect(jsonPath("$.data.role").value("EMPLOYEE"));
        } finally {
            jdbc.update("UPDATE sys_user SET role = 'EMPLOYEE' WHERE username = ?", EMPLOYEE);
        }
    }
}
