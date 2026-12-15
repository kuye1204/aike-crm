package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Project;
import com.aike.crm.entity.Quotation;
import com.aike.crm.entity.FollowRecord;
import com.aike.crm.entity.Payment;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.service.ProjectService;
import com.aike.crm.service.QuotationService;
import com.aike.crm.service.FollowRecordService;
import com.aike.crm.service.PaymentService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final org.springframework.jdbc.core.JdbcTemplate contractDb;
    private final ProjectService projectService;
    private final CustomerMapper customerMapper;
    private final QuotationService quotationService;
    private final FollowRecordService followRecordService;
    private final PaymentService paymentService;

    @PostMapping
    public ApiResponse<Project> create(@Valid @RequestBody Project project) {
        validateCustomerExists(project.getCustomerId());

        project.setId(null);
        project.setCreatedAt(null);
        project.setUpdatedAt(null);

        if (project.getPrice() == null) {
            project.setPrice(BigDecimal.ZERO);
        }

        if (project.getPaidAmount() == null) {
            project.setPaidAmount(BigDecimal.ZERO);
        }

        projectService.save(project);
        return ApiResponse.success(project);
    }

    @GetMapping("/customer/{customerId}")
    public ApiResponse<List<Project>> listByCustomerId(@PathVariable Long customerId) {
        validateCustomerExists(customerId);

        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Project::getCustomerId, customerId)
                .orderByDesc(Project::getCreatedAt);

        return ApiResponse.success(projectService.list(wrapper));
    }

    @GetMapping("/{id}")
    public ApiResponse<Project> getById(@PathVariable Long id) {
        Project project = projectService.getById(id);
        if (project == null) {
            throw new BusinessException("项目不存在");
        }

        return ApiResponse.success(project);
    }

    @GetMapping
    public ApiResponse<Page<Project>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String projectName,
            @RequestParam(required = false) String projectType,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String status) {

        LambdaQueryWrapper<Project> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(customerId != null, Project::getCustomerId, customerId)
                .like(projectName != null && !projectName.isBlank(), Project::getProjectName, projectName)
                .eq(projectType != null && !projectType.isBlank(), Project::getProjectType, projectType)
                .eq(source != null && !source.isBlank(), Project::getSource, source)
                .eq(status != null && !status.isBlank(), Project::getStatus, status)
                .orderByDesc(Project::getCreatedAt);

        Page<Project> pageResult = projectService.page(new Page<>(page, size), wrapper);

        return ApiResponse.success(pageResult);
    }

    @PutMapping("/{id}")
    public ApiResponse<Project> update(@PathVariable Long id, @Valid @RequestBody Project project) {
        Project existing = projectService.getById(id);
        if (existing == null) {
            throw new BusinessException("项目不存在");
        }

        validateCustomerExists(project.getCustomerId());

        project.setId(id);
        project.setCreatedAt(existing.getCreatedAt());
        project.setUpdatedAt(null);

        if (project.getPrice() == null) {
            project.setPrice(BigDecimal.ZERO);
        }

        if (project.getPaidAmount() == null) {
            project.setPaidAmount(BigDecimal.ZERO);
        }

        projectService.updateById(project);

        return ApiResponse.success(projectService.getById(id));
    }

    @org.springframework.transaction.annotation.Transactional
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        Project project = projectService.getById(id);
        if (project == null) {
            throw new BusinessException("项目不存在");
        }

        if (contractDb.queryForObject("SELECT COUNT(*) FROM crm_contract WHERE project_id=?", Integer.class, id) > 0)
            throw new BusinessException(409, "该项目有关联合同，请保留项目和合同记录，可将项目状态改为已取消");

        quotationService.remove(
                new LambdaQueryWrapper<Quotation>()
                        .eq(Quotation::getProjectId, id)
        );

        followRecordService.remove(
                new LambdaQueryWrapper<FollowRecord>()
                        .eq(FollowRecord::getProjectId, id)
        );

        paymentService.remove(
                new LambdaQueryWrapper<Payment>()
                        .eq(Payment::getProjectId, id)
        );

        boolean removed = projectService.removeById(id);
        if (!removed) {
            throw new BusinessException("项目删除失败");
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
}