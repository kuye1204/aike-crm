package com.aike.crm.b2b.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MergeRequest(
        @NotNull(message = "目标客户不能为空") Long targetId,
        @NotNull(message = "必须明确确认合并") Boolean confirm,
        @Size(max = 500) String note) {
}
