package com.aike.crm.gmail.client;

public interface GmailClient {

    GmailProfile profile(String accessToken);

    String labelId(String accessToken, String labelName);

    java.util.List<String> labelNames(String accessToken);

    GmailBatch fetch(String accessToken, String labelId, String historyId, int maxResults);

    GmailMessage fetchMessage(String accessToken, String messageId);

    void revoke(String token);
}
