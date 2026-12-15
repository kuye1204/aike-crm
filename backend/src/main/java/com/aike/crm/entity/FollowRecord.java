package com.aike.crm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import jakarta.validation.constraints.Size;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("follow_record")
public class FollowRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotNull(message = "客户ID不能为空")
    private Long customerId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long projectId;

    @Size(max = 50)
    private String followType;

    @NotBlank(message = "跟进内容不能为空")
    @Size(max = 10000)
    private String content;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime nextFollowTime;

    @Size(max = 50)
    private String result;

    @Size(max = 50)
    private String operatorName;

    @Size(max = 500)
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
