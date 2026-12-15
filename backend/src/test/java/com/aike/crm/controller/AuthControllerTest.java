package com.aike.crm.controller;

import com.aike.crm.common.Result;
import com.aike.crm.dto.LoginRequest;
import com.aike.crm.dto.LoginResponse;
import com.aike.crm.entity.SysUser;
import com.aike.crm.mapper.SysUserMapper;
import com.aike.crm.security.AuthUser;
import com.aike.crm.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-0123456789abcdef";

    private final SysUserMapper sysUserMapper = mock(SysUserMapper.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService(SECRET, 1);
    private final AuthController controller = new AuthController(sysUserMapper, passwordEncoder, jwtService);

    private SysUser user(String rawPassword, Integer status, String role) {
        SysUser user = new SysUser();
        user.setId(1L);
        user.setUsername("alice");
        user.setRealName("Alice");
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setStatus(status);
        user.setRole(role);
        return user;
    }

    private LoginRequest loginRequest(String username, String password) {
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    @Test
    void correctPasswordIssuesTokenWithRole() {
        when(sysUserMapper.selectOne(any())).thenReturn(user("secret123", 1, "ADMIN"));

        ResponseEntity<Result<LoginResponse>> response = controller.login(loginRequest("alice", "secret123"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        LoginResponse body = response.getBody().getData();
        assertNotNull(body.getToken());
        assertEquals(1L, body.getUserId());
        var claims = jwtService.parse(body.getToken());
        assertEquals("1", claims.getSubject());
        assertEquals("ADMIN", claims.get("role", String.class));
    }

    @Test
    void wrongPasswordReturns401() {
        when(sysUserMapper.selectOne(any())).thenReturn(user("secret123", 1, "EMPLOYEE"));

        ResponseEntity<Result<LoginResponse>> response = controller.login(loginRequest("alice", "wrong"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(401, response.getBody().getCode());
    }

    @Test
    void unknownUserReturns401() {
        when(sysUserMapper.selectOne(any())).thenReturn(null);

        ResponseEntity<Result<LoginResponse>> response = controller.login(loginRequest("ghost", "secret123"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(401, response.getBody().getCode());
    }

    @Test
    void disabledUserReturns401() {
        when(sysUserMapper.selectOne(any())).thenReturn(user("secret123", 0, "EMPLOYEE"));

        ResponseEntity<Result<LoginResponse>> response = controller.login(loginRequest("alice", "secret123"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(401, response.getBody().getCode());
    }

    @Test
    void blankPasswordReturns401() {
        ResponseEntity<Result<LoginResponse>> response = controller.login(loginRequest("alice", ""));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(401, response.getBody().getCode());
    }

    @Test
    void meReturnsAuthenticatedPrincipal() {
        var authentication = new UsernamePasswordAuthenticationToken(
                new AuthUser(5L, "bob", "Bob", "EMPLOYEE"), null, List.of());

        Result<LoginResponse> result = controller.me(authentication);

        assertEquals("bob", result.getData().getUsername());
        assertEquals(5L, result.getData().getUserId());
        assertEquals("Bob", result.getData().getRealName());
        assertEquals("EMPLOYEE", result.getData().getRole());
    }
}
