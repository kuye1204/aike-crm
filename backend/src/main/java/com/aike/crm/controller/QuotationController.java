package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Quotation;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.mapper.ProjectMapper;
import com.aike.crm.service.QuotationService;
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

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/quotations")
@RequiredArgsConstructor
public class QuotationController {

    private final QuotationService quotationService;
    private final com.aike.crm.service.QuoteLifecycleService lifecycle;
    private final CustomerMapper customerMapper;
    private final ProjectMapper projectMapper;

    @PostMapping
    @org.springframework.transaction.annotation.Transactional
    public ApiResponse<Quotation> create(@Valid @RequestBody Quotation quotation) {
        validateCustomerExists(quotation.getCustomerId());
        validateProjectExists(quotation.getProjectId());
        quotation.setId(null);
        quotation.setCreatedAt(null);
        quotation.setUpdatedAt(null);
        if (quotation.getAmount() == null) {
            quotation.setAmount(BigDecimal.ZERO);
        }
        if (quotation.getTaxRate() == null) {
            quotation.setTaxRate(BigDecimal.ZERO);
        }
        if (quotation.getFinalAmount() == null) {
            quotation.setFinalAmount(BigDecimal.ZERO);
        }
        if (quotation.getTaxIncluded() == null) {
            quotation.setTaxIncluded(false);
        }
        quotationService.save(quotation);
        lifecycle.snapshot(quotation.getId());
        return ApiResponse.success(quotation);
    }

    @GetMapping("/project/{projectId}")
    public ApiResponse<List<Quotation>> listByProjectId(@PathVariable Long projectId) {
        validateProjectExists(projectId);
        LambdaQueryWrapper<Quotation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Quotation::getProjectId, projectId)
                .orderByDesc(Quotation::getCreatedAt);
        return ApiResponse.success(quotationService.list(wrapper));
    }

    @GetMapping("/customer/{customerId}")
    public ApiResponse<List<Quotation>> listByCustomerId(@PathVariable Long customerId) {
        validateCustomerExists(customerId);
        LambdaQueryWrapper<Quotation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Quotation::getCustomerId, customerId)
                .orderByDesc(Quotation::getCreatedAt);
        return ApiResponse.success(quotationService.list(wrapper));
    }

    @GetMapping("/{id}")
    public ApiResponse<Quotation> getById(@PathVariable Long id) {
        Quotation quotation = quotationService.getById(id);
        if (quotation == null) {
            throw new BusinessException("报价不存在");
        }
        return ApiResponse.success(quotation);
    }

    @GetMapping
    public ApiResponse<Page<Quotation>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) String quotationNo,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String status) {
        LambdaQueryWrapper<Quotation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(customerId != null, Quotation::getCustomerId, customerId)
                .eq(projectId != null, Quotation::getProjectId, projectId)
                .like(quotationNo != null && !quotationNo.isBlank(), Quotation::getQuotationNo, quotationNo)
                .like(title != null && !title.isBlank(), Quotation::getTitle, title)
                .eq(status != null && !status.isBlank(), Quotation::getStatus, status)
                .orderByDesc(Quotation::getCreatedAt);
        Page<Quotation> pageResult = quotationService.page(new Page<>(page, size), wrapper);
        return ApiResponse.success(pageResult);
    }

    @org.springframework.transaction.annotation.Transactional
    @PutMapping("/{id}")
    public ApiResponse<Quotation> update(@PathVariable Long id, @Valid @RequestBody Quotation quotation) {
        lifecycle.beforeEdit(id);
        Quotation existing = quotationService.getById(id);
        if (existing == null) {
            throw new BusinessException("报价不存在");
        }
        validateCustomerExists(quotation.getCustomerId());
        validateProjectExists(quotation.getProjectId());
        quotation.setId(id);
        quotation.setCreatedAt(existing.getCreatedAt());
        quotation.setUpdatedAt(null);
        quotationService.updateById(quotation);
        lifecycle.snapshot(id);
        return ApiResponse.success(quotationService.getById(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        throw new BusinessException(409, "为保留报价历史，报价不再直接删除；未确认报价可改为已拒绝");
    }

    private void validateCustomerExists(Long customerId) {
        if (customerId == null) {
            throw new BusinessException("客户ID不能为空");
        }
        if (customerMapper.selectById(customerId) == null) {
            throw new BusinessException("关联客户不存在");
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
