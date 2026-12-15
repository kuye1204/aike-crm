package com.aike.crm.b2b;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("crm_email_event")
public class EmailEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long customerId;

    private String externalSource;

    private String externalMessageId;

    private String threadId;

    private String subject;

    private String direction;

    private String emailStatus;

    private LocalDateTime occurredAt;

    private String provider;

    private String accountEmail;

    private String fromEmail;

    private String toEmail;

    private String eventType;

    private String syncState;

    private String source;

    private LocalDateTime lastSeenAt;

    private Boolean needsReview;

    private String matchStatus;

    private String deliveryStatus;

    private String linkedBy;

    private LocalDateTime linkedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
