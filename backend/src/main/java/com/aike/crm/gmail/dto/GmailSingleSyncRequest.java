package com.aike.crm.gmail.dto;

import jakarta.validation.constraints.NotBlank;

public class GmailSingleSyncRequest {
    @NotBlank(message = "messageId 不能为空")
    private String messageId;

    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }
}
