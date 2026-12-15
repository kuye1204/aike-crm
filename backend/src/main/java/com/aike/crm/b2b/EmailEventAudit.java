package com.aike.crm.b2b;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("crm_email_event_audit")
public class EmailEventAudit {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long eventId;
    private String action;
    private String actor;
    private String beforeJson;
    private String afterJson;
    private LocalDateTime createdAt;
}
