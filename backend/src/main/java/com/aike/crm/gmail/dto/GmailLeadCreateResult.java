package com.aike.crm.gmail.dto;

import java.util.List;

public record GmailLeadCreateResult(
        String status,
        Long customerId,
        String customerName,
        List<GmailCandidate> duplicates) {
}
