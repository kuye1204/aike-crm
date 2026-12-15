package com.aike.crm.gmail.service;

import com.aike.crm.gmail.client.GmailMessage;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GmailMessageClassifier {

    public record Classification(
            String type,
            String direction,
            String fromEmail,
            String toEmail,
            String failedRecipient,
            String threadId,
            String messageId,
            LocalDateTime occurredAt,
            boolean autoReply,
            boolean bounce) {
    }

    private static final Pattern EMAIL = Pattern.compile("<([^>]+)>|([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})");

    public Classification classify(GmailMessage message, String accountEmail) {
        Map<String, String> headers = message.headers();
        String from = firstEmail(message.from());
        String to = firstEmail(message.to());
        String subject = header(headers, "Subject").toLowerCase(Locale.ROOT);
        String fromLower = from == null ? "" : from.toLowerCase(Locale.ROOT);
        boolean outbound = accountEmail != null && accountEmail.equalsIgnoreCase(from);
        boolean bounce = fromLower.contains("mailer-daemon")
                || fromLower.contains("postmaster")
                || subject.startsWith("delivery status notification")
                || subject.startsWith("undelivered mail")
                || subject.startsWith("delivery incomplete");
        String failedRecipient = firstEmail(header(headers, "X-Failed-Recipients"));
        boolean autoReply = isAutoReply(headers);
        String type;
        if (bounce) type = "BOUNCED";
        else if (outbound) type = "SENT";
        else if (autoReply) type = "AUTO_REPLY";
        else type = "INBOUND";

        return new Classification(
                type,
                outbound ? "OUTBOUND" : "INBOUND",
                from,
                to,
                failedRecipient,
                message.threadId(),
                message.id(),
                LocalDateTime.ofInstant(Instant.ofEpochMilli(message.internalDate()), ZoneOffset.UTC),
                autoReply,
                bounce);
    }

    public String firstEmail(String value) {
        if (value == null || value.isBlank()) return null;
        Matcher matcher = EMAIL.matcher(value);
        if (matcher.find()) {
            return (matcher.group(1) != null ? matcher.group(1) : matcher.group(2)).trim().toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private boolean isAutoReply(Map<String, String> headers) {
        String autoSubmitted = header(headers, "Auto-Submitted").toLowerCase(Locale.ROOT);
        if (!autoSubmitted.isBlank() && !"no".equals(autoSubmitted)) return true;
        String precedence = header(headers, "Precedence").toLowerCase(Locale.ROOT);
        if ("bulk".equals(precedence) || "list".equals(precedence) || "junk".equals(precedence)) return true;
        return !header(headers, "List-Id").isBlank();
    }

    private String header(Map<String, String> headers, String name) {
        if (headers == null) return "";
        return headers.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue)
                .findFirst().orElse("");
    }
}
