package com.aike.crm.b2b.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record FollowUpRequest(
        @NotBlank(message = "跟进内容不能为空") @Size(max = 10000) String content,
        @Size(max = 50) String followType,
        @Size(max = 50) String result,
        @Size(max = 50) String operatorName,
        @Size(max = 500) String remark,
        LocalDateTime nextFollowTime) {
}
