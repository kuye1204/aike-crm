package com.aike.crm.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RolesTest {

    @Test
    void normalizesAdminVariants() {
        assertEquals(Roles.ADMIN, Roles.normalize("ADMIN"));
        assertEquals(Roles.ADMIN, Roles.normalize("admin"));
        assertEquals(Roles.ADMIN, Roles.normalize("管理员"));
    }

    @Test
    void defaultsUnknownOrBlankToEmployee() {
        assertEquals(Roles.EMPLOYEE, Roles.normalize(null));
        assertEquals(Roles.EMPLOYEE, Roles.normalize(""));
        assertEquals(Roles.EMPLOYEE, Roles.normalize("sales"));
    }
}
