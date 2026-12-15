package com.aike.crm.b2b.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StageChangeRequest(
        @NotBlank(message = "阶段不能为空") String stage,
        @Size(max = 50) String ownerName,
        @Size(max = 500) String note) {
}
