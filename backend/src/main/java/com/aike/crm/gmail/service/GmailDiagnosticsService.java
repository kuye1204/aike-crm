package com.aike.crm.gmail.service;

import com.aike.crm.gmail.GmailAccount;
import com.aike.crm.gmail.client.GmailBatch;
import com.aike.crm.gmail.client.GmailClient;
import com.aike.crm.gmail.dto.GmailDiagnostic;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GmailDiagnosticsService {

    private final GmailOAuthService oauthService;
    private final GmailClient gmailClient;

    public GmailDiagnostic diagnose() {
        GmailAccount account = oauthService.currentAccount();
        if (account == null) {
            return new GmailDiagnostic(false, null, false, false, 0, List.of(), null, false);
        }
        String access = oauthService.accessToken(account);
        List<String> names = gmailClient.labelNames(access);
        long messageCount = 0;
        if (account.getLabelId() != null && !account.getLabelId().isBlank()) {
            GmailBatch batch = gmailClient.fetch(access, account.getLabelId(), null, 10);
            messageCount = batch.messages().size();
        }
        return new GmailDiagnostic(
                true,
                account.getLabelName(),
                names.contains(account.getLabelName()),
                account.getLabelId() != null && !account.getLabelId().isBlank(),
                messageCount,
                names,
                account.getHistoryId(),
                Boolean.TRUE.equals(account.getLabelInitialized()));
    }
}
