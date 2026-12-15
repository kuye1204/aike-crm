package com.aike.crm.b2b;

import java.util.Set;

public final class B2bConstants {

    public static final String BUSINESS_TYPE_B2B = "B2B";
    public static final String BUSINESS_TYPE_B2C = "B2C";

    public static final String STAGE_LEAD = "LEAD";
    public static final Set<String> STAGES = Set.of(
            "LEAD", "CONTACTED", "REPLIED", "QUALIFIED", "QUOTED",
            "WON", "LOST", "BOUNCED", "ON_HOLD");

    public static final String EMAIL_NOT_CONTACTED = "NOT_CONTACTED";
    public static final Set<String> EMAIL_STATUSES = Set.of(
            "NOT_CONTACTED", "SENT", "FAILED", "BOUNCED", "REPLIED", "UNKNOWN");

    public static final Set<String> EMAIL_DIRECTIONS = Set.of("OUTBOUND", "INBOUND");
    public static final Set<String> EMAIL_EVENT_STATUSES = Set.of(
            "SENT", "FAILED", "BOUNCED", "REPLIED", "UNKNOWN");

    private B2bConstants() {
    }

    public static String stage(String value) {
        if (value == null || value.isBlank()) {
            return STAGE_LEAD;
        }
        String normalized = value.trim().toUpperCase();
        if (!STAGES.contains(normalized)) {
            throw new IllegalArgumentException("不支持的跟进阶段");
        }
        return normalized;
    }

    public static String emailStatus(String value) {
        if (value == null || value.isBlank()) {
            return EMAIL_NOT_CONTACTED;
        }
        String normalized = value.trim().toUpperCase();
        if (!EMAIL_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("不支持的邮件状态");
        }
        return normalized;
    }

    public static String direction(String value) {
        if (value == null || !EMAIL_DIRECTIONS.contains(value.trim().toUpperCase())) {
            throw new IllegalArgumentException("不支持的邮件方向");
        }
        return value.trim().toUpperCase();
    }

    public static String eventStatus(String value) {
        if (value == null || !EMAIL_EVENT_STATUSES.contains(value.trim().toUpperCase())) {
            throw new IllegalArgumentException("不支持的邮件事件状态");
        }
        return value.trim().toUpperCase();
    }
}
