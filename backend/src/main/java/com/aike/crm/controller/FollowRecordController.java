package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.FollowRecord;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.mapper.ProjectMapper;
import com.aike.crm.service.FollowRecordService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/follow-records")
@RequiredArgsConstructor
public class FollowRecordController {

    private final FollowRecordService followRecordService;
    private final CustomerMapper customerMapper;
    private final ProjectMapper projectMapper;

    @PostMapping
    public ApiResponse<FollowRecord> create(@Valid @RequestBody FollowRecord followRecord) {
        validateAssociation(followRecord);
        followRecord.setId(null);
        followRecord.setCreatedAt(null);
        followRecord.setUpdatedAt(null);
        followRecordService.save(followRecord);
        return ApiResponse.success(followRecord);
    }

    @GetMapping("/customer/{customerId}")
    public ApiResponse<List<FollowRecord>> listByCustomerId(@PathVariable Long customerId) {
        validateCustomerExists(customerId);
        LambdaQueryWrapper<FollowRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FollowRecord::getCustomerId, customerId)
                .orderByDesc(FollowRecord::getCreatedAt);
        return ApiResponse.success(followRecordService.list(wrapper));
    }

    @GetMapping("/project/{projectId}")
    public ApiResponse<List<FollowRecord>> listByProjectId(@PathVariable Long projectId) {
        validateProjectExists(projectId);
        LambdaQueryWrapper<FollowRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FollowRecord::getProjectId, projectId)
                .orderByDesc(FollowRecord::getCreatedAt);
        return ApiResponse.success(followRecordService.list(wrapper));
    }

    @GetMapping("/{id}")
    public ApiResponse<FollowRecord> getById(@PathVariable Long id) {
        FollowRecord followRecord = followRecordService.getById(id);
        if (followRecord == null) {
            throw new BusinessException("跟进记录不存在");
        }
        return ApiResponse.success(followRecord);
    }

    @GetMapping
    public ApiResponse<Page<FollowRecord>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) String followType,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) String operatorName,
            @RequestParam(required = false) String dueStatus) {
        if (page < 1 || size < 1 || size > 100) {
            throw new BusinessException(400, "页码必须大于零，每页数量为1至100");
        }
        LambdaQueryWrapper<FollowRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(customerId != null, FollowRecord::getCustomerId, customerId)
                .eq(projectId != null, FollowRecord::getProjectId, projectId)
                .eq(followType != null && !followType.isBlank(), FollowRecord::getFollowType, followType)
                .eq(result != null && !result.isBlank(), FollowRecord::getResult, result)
                .eq(operatorName != null && !operatorName.isBlank(), FollowRecord::getOperatorName, operatorName)
                .orderByDesc(FollowRecord::getCreatedAt)
                .orderByDesc(FollowRecord::getId);
        applyDueFilter(wrapper, dueStatus, LocalDateTime.now());
        Page<FollowRecord> pageResult = followRecordService.page(new Page<>(page, size), wrapper);
        return ApiResponse.success(pageResult);
    }

    @PutMapping("/{id}")
    public ApiResponse<FollowRecord> update(@PathVariable Long id, @Valid @RequestBody FollowRecord followRecord) {
        FollowRecord existing = followRecordService.getById(id);
        if (existing == null) {
            throw new BusinessException("跟进记录不存在");
        }
        validateAssociation(followRecord);
        followRecord.setId(id);
        followRecord.setCreatedAt(existing.getCreatedAt());
        followRecord.setUpdatedAt(null);
        followRecordService.updateById(followRecord);
        return ApiResponse.success(followRecordService.getById(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        boolean removed = followRecordService.removeById(id);
        if (!removed) {
            throw new BusinessException("跟进记录不存在");
        }
        return ApiResponse.success();
    }

    private void validateCustomerExists(Long customerId) {
        if (customerId == null) {
            throw new BusinessException("客户ID不能为空");
        }
        if (customerMapper.selectById(customerId) == null) {
            throw new BusinessException("关联客户不存在");
        }
    }

    private void validateAssociation(FollowRecord record) {
        validateCustomerExists(record.getCustomerId());
        if (record.getProjectId() != null) {
            var project = projectMapper.selectById(record.getProjectId());
            if (project == null) throw new BusinessException(400, "关联项目不存在");
            if (!record.getCustomerId().equals(project.getCustomerId())) {
                throw new BusinessException(400, "所选项目不属于当前客户");
            }
        }
    }

    static void applyDueFilter(LambdaQueryWrapper<FollowRecord> wrapper, String status, LocalDateTime now) {
        if (status == null || status.isBlank()) return;
        if (!List.of("overdue", "today", "upcoming", "unscheduled").contains(status)) {
            throw new BusinessException(400, "不支持的跟进时间筛选");
        }
        // 已成交、无效为结束结果；历史记录仍可在“全部”中查看。
        wrapper.and(w -> w.isNull(FollowRecord::getResult)
                .or().notIn(FollowRecord::getResult, List.of("已成交", "无效")));
        var today = now.toLocalDate().atStartOfDay();
        switch (status) {
            case "overdue" -> wrapper.lt(FollowRecord::getNextFollowTime, now);
            case "today" -> wrapper.ge(FollowRecord::getNextFollowTime, today)
                    .lt(FollowRecord::getNextFollowTime, today.plusDays(1));
            case "upcoming" -> wrapper.ge(FollowRecord::getNextFollowTime, today.plusDays(1));
            case "unscheduled" -> wrapper.isNull(FollowRecord::getNextFollowTime);
            default -> throw new IllegalStateException();
        }
    }

    private void validateProjectExists(Long projectId) {
        if (projectId == null) {
            throw new BusinessException("项目ID不能为空");
        }
        if (projectMapper.selectById(projectId) == null) {
            throw new BusinessException("关联项目不存在");
        }
    }
}
