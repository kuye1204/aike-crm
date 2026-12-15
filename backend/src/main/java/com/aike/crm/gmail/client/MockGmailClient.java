package com.aike.crm.gmail.client;

import com.aike.crm.gmail.GmailProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(prefix = "gmail", name = "mock", havingValue = "true", matchIfMissing = true)
public class MockGmailClient implements GmailClient {

    private static final String ACCOUNT = "mock-gmail@aike.test";
    private static final String LABEL = "Label_AIKE_B2B";
    private static final String M1 = "<mock-m1@aike.test>";
    private static final long BASE = Instant.parse("2026-11-29T10:00:00Z").toEpochMilli();

    private final GmailProperties properties;

    public MockGmailClient(GmailProperties properties) {
        this.properties = properties;
    }

    @Override
    public GmailProfile profile(String accessToken) {
        return new GmailProfile(properties.getMockAccountEmail(), "mock-0");
    }

    @Override
    public String labelId(String accessToken, String labelName) {
        return properties.getLabelName().equals(labelName) ? LABEL : null;
    }

    @Override
    public List<String> labelNames(String accessToken) {
        return List.of(properties.getLabelName());
    }

    @Override
    public GmailBatch fetch(String accessToken, String labelId, String historyId, int maxResults) {
        if (!LABEL.equals(labelId)) {
            return new GmailBatch(List.of(), historyId, false);
        }
        if ("mock-1".equals(historyId)) {
            return new GmailBatch(List.of(), "mock-1", false);
        }
        List<GmailMessage> messages = List.of(
                message("mock-m1", "mock-t1", ACCOUNT, "buyer1@example.test",
                        Map.of("Message-ID", M1, "To", "buyer1@example.test"),
                        BASE, "SENT"),
                message("mock-m2", "mock-t1", "mailer-daemon@googlemail.com", ACCOUNT,
                        Map.of("Message-ID", "<mock-m2@aike.test>", "To", ACCOUNT,
                                "X-Failed-Recipients", "buyer2@example.test",
                                "In-Reply-To", M1, "References", M1,
                                "Subject", "Delivery Status Notification (Failure)"),
                        BASE + 60_000, "BOUNCED"),
                message("mock-m3", "mock-t1", "buyer1@example.test", ACCOUNT,
                        Map.of("Message-ID", "<mock-m3@aike.test>", "To", ACCOUNT,
                                "In-Reply-To", M1, "References", M1,
                                "Subject", "Re: synthetic business introduction"),
                        BASE + 120_000, "REPLIED"),
                message("mock-m4", "mock-t2", "buyer2@example.test", ACCOUNT,
                        Map.of("Message-ID", "<mock-m4@aike.test>", "To", ACCOUNT,
                                "Auto-Submitted", "auto-replied",
                                "Subject", "Automatic reply: out of office"),
                        BASE + 180_000, "AUTO_REPLY"),
                message("mock-m5", "mock-t3", "unknown@unapproved.test", ACCOUNT,
                        Map.of("Message-ID", "<mock-m5@aike.test>", "To", ACCOUNT,
                                "Subject", "Unrelated inbound"),
                        BASE + 240_000, "UNMATCHED")
        );
        return new GmailBatch(messages, "mock-1", false);
    }

    @Override
    public GmailMessage fetchMessage(String accessToken, String messageId) {
        return fetch(accessToken, LABEL, null, 100).messages().stream()
                .filter(message -> message.id().equals(messageId))
                .findFirst().orElse(null);
    }

    @Override
    public void revoke(String token) {
        // Mock token has no remote state.
    }

    private GmailMessage message(String id, String threadId, String from, String to,
                                 Map<String, String> headers, long date, String label) {
        return new GmailMessage(id, threadId, "mock-1", from, to, headers, date, List.of(LABEL, label));
    }
}
