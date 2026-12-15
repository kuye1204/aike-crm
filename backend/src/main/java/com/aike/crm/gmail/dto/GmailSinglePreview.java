package com.aike.crm.gmail.dto;

public record GmailSinglePreview(
        String messageId,
        String accountEmail,
        String from,
        String to,
        String subject,
        java.util.List<String> labelIds,
        String labelName,
        boolean labelMatched,
        String direction,
        String type,
        boolean wouldInsert,
        Long existingEventId) {
}
