package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.SysUser;
import com.aike.crm.mapper.SysUserMapper;
import com.aike.crm.security.Roles;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;

    public record UserView(Long id, String username, String realName, String role, Integer status) {
        static UserView from(SysUser user) {
            return new UserView(user.getId(), user.getUsername(), user.getRealName(),
                    Roles.normalize(user.getRole()), user.getStatus());
        }
    }

    public record UserRequest(String username, String password, String realName, String role, Integer status) {
    }

    @GetMapping
    public ApiResponse<List<UserView>> list(@RequestParam(required = false) String query) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (query != null && !query.isBlank()) {
            String value = query.trim();
            wrapper.and(w -> w.like(SysUser::getUsername, value).or().like(SysUser::getRealName, value));
        }
        wrapper.orderByAsc(SysUser::getId);
        return ApiResponse.success(sysUserMapper.selectList(wrapper).stream().map(UserView::from).toList());
    }

    @PostMapping
    public ApiResponse<UserView> create(@RequestBody UserRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        String password = request.password() == null ? "" : request.password();
        if (username.length() < 3 || username.length() > 50) {
            throw new BusinessException(400, "username must be 3-50 characters");
        }
        if (password.length() < 8) {
            throw new BusinessException(400, "password must be at least 8 characters");
        }
        Long count = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
        if (count != null && count > 0) {
            throw new BusinessException(409, "username already exists");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRealName(clean(request.realName(), username));
        user.setRole(Roles.normalize(request.role()));
        user.setStatus(request.status() != null && request.status() == 0 ? 0 : 1);
        sysUserMapper.insert(user);
        return ApiResponse.success(UserView.from(user));
    }

    @PutMapping("/{id}")
    public ApiResponse<UserView> update(@PathVariable Long id, @RequestBody UserRequest request) {
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "user not found");
        }
        String nextRole = request.role() == null ? Roles.normalize(user.getRole()) : Roles.normalize(request.role());
        int nextStatus = request.status() == null ? (user.getStatus() == null ? 1 : user.getStatus()) : (request.status() == 0 ? 0 : 1);
        boolean wasActiveAdmin = Roles.ADMIN.equals(Roles.normalize(user.getRole())) && Integer.valueOf(1).equals(user.getStatus());
        boolean willBeActiveAdmin = Roles.ADMIN.equals(nextRole) && nextStatus == 1;
        if (wasActiveAdmin && !willBeActiveAdmin) {
            Long activeAdmins = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getRole, Roles.ADMIN).eq(SysUser::getStatus, 1));
            if (activeAdmins != null && activeAdmins <= 1) {
                throw new BusinessException(400, "cannot disable or demote the last active admin");
            }
        }
        if (request.realName() != null) user.setRealName(clean(request.realName(), user.getUsername()));
        user.setRole(nextRole);
        user.setStatus(nextStatus);
        if (request.password() != null && !request.password().isEmpty()) {
            if (request.password().length() < 8) {
                throw new BusinessException(400, "password must be at least 8 characters");
            }
            user.setPassword(passwordEncoder.encode(request.password()));
        }
        sysUserMapper.updateById(user);
        return ApiResponse.success(UserView.from(user));
    }

    private String clean(String value, String fallback) {
        String text = value == null ? "" : value.trim();
        return text.isEmpty() ? fallback : text.substring(0, Math.min(text.length(), 50));
    }
}
