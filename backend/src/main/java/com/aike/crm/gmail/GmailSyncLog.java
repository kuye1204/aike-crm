package com.aike.crm.gmail;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("gmail_sync_log")
public class GmailSyncLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long accountId;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private String status;

    private Integer fetched;

    private Integer inserted;

    private Integer needsReview;

    private String historyId;

    private String errorCode;

    private String errorMessage;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
