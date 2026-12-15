package com.aike.crm.gmail;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GmailIsolationGuard {

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @Value("${gmail.allow-non-test-db:false}")
    private boolean allowNonTestDb;

    @PostConstruct
    public void verify() {
        if (!allowNonTestDb && (datasourceUrl == null || !datasourceUrl.toLowerCase().contains("_test"))) {
            throw new IllegalStateException("Gmail P1 requires an isolated *_test datasource. "
                    + "Set gmail.allow-non-test-db=true only after explicit production approval.");
        }
    }
}
