package com.aike.crm.gmail;

import com.aike.crm.gmail.client.GmailMessage;
import com.aike.crm.gmail.service.GmailMessageClassifier;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GmailMessageClassifierTest {

    private final GmailMessageClassifier classifier = new GmailMessageClassifier();
    private final long date = Instant.parse("2026-11-29T10:00:00Z").toEpochMilli();

    @Test
    void identifiesOutboundAndBounceAndAutoReply() {
        GmailMessage sent = message("m1", "a@aike.test", "buyer@example.test", Map.of(
                "Message-ID", "<m1@aike.test>"));
        var sentResult = classifier.classify(sent, "a@aike.test");
        assertEquals("SENT", sentResult.type());
        assertEquals("OUTBOUND", sentResult.direction());
        assertEquals("buyer@example.test", sentResult.toEmail());

        GmailMessage bounce = message("m2", "mailer-daemon@googlemail.com", "a@aike.test", Map.of(
                "X-Failed-Recipients", "missing@example.test",
                "Subject", "Delivery Status Notification (Failure)"));
        var bounceResult = classifier.classify(bounce, "a@aike.test");
        assertEquals("BOUNCED", bounceResult.type());
        assertEquals("missing@example.test", bounceResult.failedRecipient());

        GmailMessage auto = message("m3", "buyer@example.test", "a@aike.test", Map.of(
                "Auto-Submitted", "auto-replied"));
        assertTrue(classifier.classify(auto, "a@aike.test").autoReply());
        assertEquals("AUTO_REPLY", classifier.classify(auto, "a@aike.test").type());
    }

    @Test
    void unknownInboundIsNotAutomaticallyReply() {
        GmailMessage inbound = message("m4", "stranger@example.test", "a@aike.test", Map.of());
        var result = classifier.classify(inbound, "a@aike.test");
        assertEquals("INBOUND", result.type());
        assertEquals("INBOUND", result.direction());
        assertFalse(result.autoReply());
    }

    @Test
    void extractsAddressWithDisplayName() {
        assertEquals("buyer@example.test", classifier.firstEmail("Buyer Name <Buyer@Example.TEST>"));
    }

    private GmailMessage message(String id, String from, String to, Map<String, String> headers) {
        return new GmailMessage(id, "thread-" + id, "history-1", from, to, headers, date, List.of("Label_AIKE_B2B"));
    }
}
