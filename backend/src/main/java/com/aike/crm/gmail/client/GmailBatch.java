package com.aike.crm.gmail.client;

import java.util.List;

public record GmailBatch(List<GmailMessage> messages, String nextHistoryId, boolean historyReset) {
}
