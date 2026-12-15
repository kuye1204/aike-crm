package com.aike.crm.gmail;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "gmail")
public class GmailProperties {

    private boolean mock = true;
    private String clientId;
    private String clientSecret;
    private String redirectUri = "http://localhost:18082/api/gmail/oauth/callback";
    private String frontendUrl = "http://localhost:5175/gmail";
    private String labelName = "AIKE-B2B";
    private String tokenKey;
    private int maxResults = 50;
    private List<String> approvedDomains = List.of();
    private String mockAccountEmail = "mock-gmail@aike.test";
    private String allowedAccount;

    public boolean realConfigured() {
        return !mock && clientId != null && !clientId.isBlank()
                && clientSecret != null && !clientSecret.isBlank()
                && tokenKey != null && !tokenKey.isBlank();
    }
}
