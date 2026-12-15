package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.service.QuoteLifecycleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/quotations/{id}")
@RequiredArgsConstructor
public class QuoteLifecycleController {
    private final QuoteLifecycleService lifecycle;
    public record Confirmation(@Min(1) int version,@NotBlank @Size(max=500) String referenceNote) {}
    public record Plan(@NotNull @DecimalMin("0") @Digits(integer=8,fraction=2) BigDecimal depositAmount,
                       @NotNull LocalDate depositDue,@NotNull LocalDate balanceDue,@Min(0) int version) {}
    @GetMapping("/versions") public ApiResponse<?> history(@PathVariable Long id) {return ApiResponse.success(lifecycle.history(id));}
    @PostMapping("/confirm-version") public ApiResponse<?> confirm(@PathVariable Long id,@Valid @RequestBody Confirmation d) {
        lifecycle.confirm(id,d.version(),d.referenceNote()); return ApiResponse.success();
    }
    @GetMapping("/payment-plan") public ApiResponse<?> plan(@PathVariable Long id) {return ApiResponse.success(lifecycle.plan(id));}
    @PutMapping("/payment-plan") public ApiResponse<?> savePlan(@PathVariable Long id,@Valid @RequestBody Plan d) {
        lifecycle.savePlan(id,d.depositAmount(),d.depositDue(),d.balanceDue(),d.version()); return ApiResponse.success(lifecycle.plan(id));
    }
}
