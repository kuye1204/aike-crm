package com.aike.crm.b2b.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record EmailEventRequest(
        @Size(max = 50) String externalSource,
        @Size(max = 191) String externalMessageId,
        @Size(max = 191) String threadId,
        @NotBlank(message = "邮件方向不能为空") String direction,
        @NotBlank(message = "邮件状态不能为空") String status,
        @NotNull(message = "邮件发生时间不能为空") LocalDateTime occurredAt) {
}
