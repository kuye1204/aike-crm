package com.aike.crm.gmail.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GmailLeadCreateRequest(
        @NotBlank(message = "公司名称不能为空")
        @Size(max = 100, message = "公司名称不能超过100个字符")
        String customerName,

        @Size(max = 50, message = "联系人不能超过50个字符")
        String contactName,

        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式不正确")
        @Size(max = 254, message = "邮箱不能超过254个字符")
        String email,

        @Size(max = 20, message = "电话不能超过20个字符")
        String phone,

        @Size(max = 64, message = "国家或地区不能超过64个字符")
        String country,

        @Size(max = 10, message = "客户类型不能超过10个字符")
        String customerType,

        @Size(max = 20, message = "客户意向不能超过20个字符")
        String pipelineStage,

        @Size(max = 500, message = "备注不能超过500个字符")
        String remark) {
}
