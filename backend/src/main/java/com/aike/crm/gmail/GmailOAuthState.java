package com.aike.crm.gmail;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("gmail_oauth_state")
public class GmailOAuthState {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String stateHash;

    private String encryptedCodeVerifier;

    private String redirectUri;

    private LocalDateTime expiresAt;

    private LocalDateTime consumedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
