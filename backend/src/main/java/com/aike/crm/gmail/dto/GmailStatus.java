package com.aike.crm.gmail.dto;

import java.time.LocalDateTime;

public record GmailStatus(
        boolean connected,
        boolean mock,
        boolean realConfigured,
        String email,
        String scope,
        String labelName,
        String labelId,
        String historyId,
        LocalDateTime lastSyncAt,
        String status,
        String lastError) {
}
