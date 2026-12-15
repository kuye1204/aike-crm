package com.aike.crm.gmail.dto;

import java.time.LocalDateTime;

public record GmailEventView(
        Long id,
        Long customerId,
        String customerName,
        String provider,
        String accountEmail,
        String fromEmail,
        String toEmail,
        String threadId,
        String messageId,
        String subject,
        String direction,
        String emailStatus,
        String eventType,
        String syncState,
        String deliveryStatus,
        String matchStatus,
        Boolean needsReview,
        String reviewStatus,
        LocalDateTime occurredAt,
        LocalDateTime lastSeenAt) {
}