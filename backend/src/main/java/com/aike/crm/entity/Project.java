package com.aike.crm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("project")
public class Project {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotNull(message = "客户ID不能为空")
    private Long customerId;

    @NotBlank(message = "项目名称不能为空")
    private String projectName;

    private String projectType;

    private String source;

    private String status;

    private BigDecimal price;

    private BigDecimal paidAmount;

    private String description;

    private String remark;

    /**
     * 项目图片
     * 对应数据库字段：project_image
     */
    private String projectImage;

    /**
     * NAS文件夹路径
     * 对应数据库字段：nas_path
     */
    private String nasPath;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}