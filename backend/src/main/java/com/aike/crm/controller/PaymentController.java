package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Payment;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.mapper.ProjectMapper;
import com.aike.crm.mapper.QuotationMapper;
import com.aike.crm.service.PaymentService;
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
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final CustomerMapper customerMapper;
    private final ProjectMapper projectMapper;
    private final QuotationMapper quotationMapper;

    @PostMapping
    public ApiResponse<Payment> create(@Valid @RequestBody Payment payment) {
        validatePayment(payment);
        payment.setId(null);
        payment.setCreatedAt(null);
        payment.setUpdatedAt(null);
        if (payment.getAmount() == null) {
            payment.setAmount(BigDecimal.ZERO);
        }
        paymentService.save(payment);
        return ApiResponse.success(payment);
    }

    @GetMapping("/project/{projectId}")
    public ApiResponse<List<Payment>> listByProjectId(@PathVariable Long projectId) {
        validateProjectExists(projectId);
        LambdaQueryWrapper<Payment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Payment::getProjectId, projectId)
                .orderByDesc(Payment::getCreatedAt);
        return ApiResponse.success(paymentService.list(wrapper));
    }

    @GetMapping("/customer/{customerId}")
    public ApiResponse<List<Payment>> listByCustomerId(@PathVariable Long customerId) {
        validateCustomerExists(customerId);
        LambdaQueryWrapper<Payment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Payment::getCustomerId, customerId)
                .orderByDesc(Payment::getCreatedAt);
        return ApiResponse.success(paymentService.list(wrapper));
    }

    @GetMapping("/quotation/{quotationId}")
    public ApiResponse<List<Payment>> listByQuotationId(@PathVariable Long quotationId) {
        validateQuotationExists(quotationId);
        LambdaQueryWrapper<Payment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Payment::getQuotationId, quotationId)
                .orderByDesc(Payment::getCreatedAt);
        return ApiResponse.success(paymentService.list(wrapper));
    }

    @GetMapping("/{id}")
    public ApiResponse<Payment> getById(@PathVariable Long id) {
        Payment payment = paymentService.getById(id);
        if (payment == null) {
            throw new BusinessException("收款不存在");
        }
        return ApiResponse.success(payment);
    }

    @GetMapping
    public ApiResponse<Page<Payment>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long quotationId,
            @RequestParam(required = false) String paymentNo,
            @RequestParam(required = false) String paymentMethod,
            @RequestParam(required = false) String status) {
        LambdaQueryWrapper<Payment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(customerId != null, Payment::getCustomerId, customerId)
                .eq(projectId != null, Payment::getProjectId, projectId)
                .eq(quotationId != null, Payment::getQuotationId, quotationId)
                .like(paymentNo != null && !paymentNo.isBlank(), Payment::getPaymentNo, paymentNo)
                .eq(paymentMethod != null && !paymentMethod.isBlank(), Payment::getPaymentMethod, paymentMethod)
                .eq(status != null && !status.isBlank(), Payment::getStatus, status)
                .orderByDesc(Payment::getCreatedAt);
        Page<Payment> pageResult = paymentService.page(new Page<>(page, size), wrapper);
        return ApiResponse.success(pageResult);
    }

    @PutMapping("/{id}")
    public ApiResponse<Payment> update(@PathVariable Long id, @Valid @RequestBody Payment payment) {
        Payment existing = paymentService.getById(id);
        if (existing == null) {
            throw new BusinessException("收款不存在");
        }
        validatePayment(payment);
        payment.setId(id);
        payment.setCreatedAt(existing.getCreatedAt());
        payment.setUpdatedAt(null);
        paymentService.updateById(payment);
        return ApiResponse.success(paymentService.getById(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        boolean removed = paymentService.removeById(id);
        if (!removed) {
            throw new BusinessException("收款不存在");
        }
        return ApiResponse.success();
    }

    private void validatePayment(Payment payment) {
        validateCustomerExists(payment.getCustomerId());
        var project = projectMapper.selectById(payment.getProjectId());
        if (project == null || !payment.getCustomerId().equals(project.getCustomerId()))
            throw new BusinessException(400, "请选择属于当前客户的项目");
        if (payment.getQuotationId() != null) {
            var quote = quotationMapper.selectById(payment.getQuotationId());
            if (quote == null || !payment.getCustomerId().equals(quote.getCustomerId()) || !payment.getProjectId().equals(quote.getProjectId()))
                throw new BusinessException(400, "报价必须属于当前客户和项目");
        }
        if (payment.getAmount() == null || payment.getAmount().signum() < 0 || payment.getAmount().compareTo(new BigDecimal("99999999.99")) > 0 || payment.getAmount().stripTrailingZeros().scale() > 2)
            throw new BusinessException(400, "收款金额必须为0至99999999.99，最多两位小数");
        if (!java.util.Set.of("已收款","部分收款","待确认","已退款","作废").contains(payment.getStatus() == null ? "" : payment.getStatus()))
            throw new BusinessException(400, "请选择有效的收款状态");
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

    private void validateQuotationExistsIfPresent(Long quotationId) {
        if (quotationId != null) {
            validateQuotationExists(quotationId);
        }
    }

    private void validateQuotationExists(Long quotationId) {
        if (quotationId == null) {
            throw new BusinessException("报价ID不能为空");
        }
        if (quotationMapper.selectById(quotationId) == null) {
            throw new BusinessException("关联报价不存在");
        }
    }
}
