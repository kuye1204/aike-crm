package com.aike.crm.controller;

import com.aike.crm.common.Result;
import com.aike.crm.dto.LoginRequest;
import com.aike.crm.dto.LoginResponse;
import com.aike.crm.entity.SysUser;
import com.aike.crm.mapper.SysUserMapper;
import com.aike.crm.security.AuthUser;
import com.aike.crm.security.Roles;
import com.aike.crm.service.JwtService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @PostMapping("/login")
    public ResponseEntity<Result<LoginResponse>> login(@RequestBody LoginRequest request) {
        if (request.getUsername() == null || request.getUsername().trim().isEmpty()) {
            return unauthorized("请输入用户名");
        }
        if (request.getPassword() == null || request.getPassword().isEmpty()) {
            return unauthorized("请输入密码");
        }

        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUsername, request.getUsername().trim())
                        .last("LIMIT 1"));

        if (user == null
                || user.getStatus() == null || user.getStatus() != 1
                || user.getPassword() == null
                || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            return unauthorized("用户名或密码错误");
        }

        String role = Roles.normalize(user.getRole());
        String token = jwtService.issue(user.getId(), user.getUsername(), user.getRealName(), role);
        LoginResponse body = new LoginResponse(
                token, user.getId(), user.getUsername(), user.getRealName(), role);
        return ResponseEntity.ok(Result.success(body));
    }

    @GetMapping("/me")
    public Result<LoginResponse> me(Authentication authentication) {
        AuthUser user = (AuthUser) authentication.getPrincipal();
        return Result.success(new LoginResponse(
                null, user.userId(), user.username(), user.realName(), user.role()));
    }

    private ResponseEntity<Result<LoginResponse>> unauthorized(String message) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Result.error(401, message));
    }
}
