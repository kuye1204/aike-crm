package com.aike.crm.security;

import java.util.Locale;

public final class Roles {

    public static final String ADMIN = "ADMIN";
    public static final String EMPLOYEE = "EMPLOYEE";

    private Roles() {
    }

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return EMPLOYEE;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        if (value.contains("ADMIN") || value.contains("管理员")) {
            return ADMIN;
        }
        return EMPLOYEE;
    }
}
