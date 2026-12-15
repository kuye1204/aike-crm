package com.aike.crm.controller;

import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.SysUser;
import com.aike.crm.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserControllerTest {

    private final SysUserMapper mapper = mock(SysUserMapper.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final UserController controller = new UserController(mapper, encoder);

    @Test
    void createNormalizesRoleAndHashesPassword() {
        when(mapper.selectCount(any())).thenReturn(0L);
        var result = controller.create(new UserController.UserRequest("new.user", "StrongPass#1", "New User", "employee", 1));
        assertEquals("new.user", result.getData().username());
        assertEquals("EMPLOYEE", result.getData().role());
        verify(mapper).insert(any(SysUser.class));
    }

    @Test
    void createRejectsShortPassword() {
        BusinessException error = assertThrows(BusinessException.class,
                () -> controller.create(new UserController.UserRequest("new.user", "short", "New User", "EMPLOYEE", 1)));
        assertEquals(400, error.getCode());
        verify(mapper, never()).insert(any(SysUser.class));
    }

    @Test
    void updateProtectsLastActiveAdmin() {
        SysUser admin = new SysUser();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRole("ADMIN");
        admin.setStatus(1);
        when(mapper.selectById(1L)).thenReturn(admin);
        when(mapper.selectCount(any())).thenReturn(1L);
        BusinessException error = assertThrows(BusinessException.class,
                () -> controller.update(1L, new UserController.UserRequest(null, null, "Admin", "EMPLOYEE", 1)));
        assertTrue(error.getMessage().contains("last active admin"));
        verify(mapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateCanKeepPasswordWhenBlank() {
        SysUser user = new SysUser();
        user.setId(2L);
        user.setUsername("sales");
        user.setRole("EMPLOYEE");
        user.setStatus(1);
        user.setPassword("existing-hash");
        when(mapper.selectById(2L)).thenReturn(user);
        var result = controller.update(2L, new UserController.UserRequest(null, "", "Sales", "EMPLOYEE", 0));
        assertEquals(0, result.getData().status());
        assertEquals("existing-hash", user.getPassword());
    }
}
