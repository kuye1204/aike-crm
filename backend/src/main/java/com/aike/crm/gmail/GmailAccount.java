package com.aike.crm.gmail;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("gmail_account")
public class GmailAccount {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String email;

    private String encryptedAccessToken;

    private String encryptedRefreshToken;

    private LocalDateTime accessExpiresAt;

    private String scope;

    private String labelName;

    private String labelId;

    private Boolean labelInitialized;

    private String historyId;

    private LocalDateTime lastSyncAt;

    private String status;

    private String lastError;

    private String connectedBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
