package com.aike.crm.security;

public record AuthUser(Long userId, String username, String realName, String role) {
}
