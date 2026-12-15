package com.aike.crm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer")
public class Customer {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "客户名称不能为空")
    private String customerName;

    private String contactName;

    private String phone;

    private String wechat;

    private String source;

    private String level;

    private String status;

    private String remark;

    private String businessType;

    @Size(max = 64)
    private String country;

    @Email(message = "邮箱格式不正确")
    @Size(max = 254)
    private String email;

    @Size(max = 255)
    private String website;

    @Size(max = 255)
    private String publicContactChannel;

    private String pipelineStage;

    private String emailStatus;

    @Size(max = 50)
    private String ownerName;

    private LocalDateTime lastContactAt;

    @Size(max = 50)
    private String externalSource;

    @Size(max = 100)
    private String externalId;

    private String normalizedEmail;

    private String normalizedCompany;

    private Long mergedIntoId;

    @TableField(exist = false)
    private LocalDateTime nextFollowAt;

    @TableField(exist = false)
    private Long openFollowUps;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
