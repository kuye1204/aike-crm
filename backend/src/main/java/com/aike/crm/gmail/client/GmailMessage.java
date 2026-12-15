package com.aike.crm.gmail.client;

import java.util.List;
import java.util.Map;

public record GmailMessage(
        String id,
        String threadId,
        String historyId,
        String from,
        String to,
        Map<String, String> headers,
        long internalDate,
        List<String> labelIds) {
}
