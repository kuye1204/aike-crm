package com.aike.crm.gmail.dto;

import jakarta.validation.constraints.NotNull;

public record GmailLinkRequest(@NotNull(message = "目标客户不能为空") Long customerId) {
}
