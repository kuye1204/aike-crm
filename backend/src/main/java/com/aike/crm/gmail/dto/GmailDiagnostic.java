package com.aike.crm.gmail.dto;

import java.util.List;

public record GmailDiagnostic(
        boolean connected,
        String labelName,
        boolean exactLabelMatch,
        boolean labelIdPresent,
        long labelMessageCount,
        List<String> labelNames,
        String historyId,
        boolean labelInitialized) {
}
