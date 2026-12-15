package com.aike.crm.controller;

import com.aike.crm.b2b.B2bConstants;
import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.service.CustomerService;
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

@RestController
@RequestMapping("/api/customers")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @PostMapping
    public ApiResponse<Customer> create(@Valid @RequestBody Customer customer) {
        customer.setId(null);
        customer.setBusinessType(B2bConstants.BUSINESS_TYPE_B2C);
        customer.setMergedIntoId(null);
        customer.setExternalSource(null);
        customer.setExternalId(null);
        customer.setEmailStatus(null);
        customer.setCreatedAt(null);
        customer.setUpdatedAt(null);
        customerService.save(customer);
        return ApiResponse.success(customer);
    }

    @GetMapping("/{id}")
    public ApiResponse<Customer> getById(@PathVariable Long id) {
        Customer customer = customerService.getById(id);
        if (customer == null || isB2b(customer)) {
            throw new BusinessException(404, "domestic customer not found");
        }
        return ApiResponse.success(customer);
    }

    @GetMapping
    public ApiResponse<Page<Customer>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String customerName,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String status) {
        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(Customer::getBusinessType)
                        .or().eq(Customer::getBusinessType, B2bConstants.BUSINESS_TYPE_B2C))
                .like(customerName != null && !customerName.isBlank(), Customer::getCustomerName, customerName)
                .eq(source != null && !source.isBlank(), Customer::getSource, source)
                .eq(level != null && !level.isBlank(), Customer::getLevel, level)
                .eq(status != null && !status.isBlank(), Customer::getStatus, status)
                .orderByDesc(Customer::getCreatedAt);
        Page<Customer> pageResult = customerService.page(new Page<>(page, size), wrapper);
        return ApiResponse.success(pageResult);
    }

    @PutMapping("/{id}")
    public ApiResponse<Customer> update(@PathVariable Long id, @Valid @RequestBody Customer customer) {
        Customer existing = customerService.getById(id);
        if (existing == null || isB2b(existing)) {
            throw new BusinessException(404, "domestic customer not found");
        }
        customer.setId(id);
        customer.setBusinessType(B2bConstants.BUSINESS_TYPE_B2C);
        customer.setMergedIntoId(null);
        customer.setExternalSource(null);
        customer.setExternalId(null);
        customer.setEmailStatus(null);
        customer.setCreatedAt(existing.getCreatedAt());
        customer.setUpdatedAt(null);
        customerService.updateById(customer);
        return ApiResponse.success(customerService.getById(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        Customer existing = customerService.getById(id);
        if (existing == null || isB2b(existing)) {
            throw new BusinessException(404, "domestic customer not found");
        }
        boolean removed = customerService.removeById(id);
        if (!removed) {
            throw new BusinessException(404, "domestic customer not found");
        }
        return ApiResponse.success();
    }

    private boolean isB2b(Customer customer) {
        return B2bConstants.BUSINESS_TYPE_B2B.equals(customer.getBusinessType());
    }
}
