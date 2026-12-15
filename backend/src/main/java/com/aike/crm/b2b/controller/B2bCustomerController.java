package com.aike.crm.b2b.controller;

import com.aike.crm.b2b.EmailEvent;
import com.aike.crm.b2b.dto.DuplicateCandidate;
import com.aike.crm.b2b.dto.EmailEventRequest;
import com.aike.crm.b2b.dto.FollowUpRequest;
import com.aike.crm.b2b.dto.MergeRequest;
import com.aike.crm.b2b.dto.StageChangeRequest;
import com.aike.crm.b2b.dto.TimelineItem;
import com.aike.crm.b2b.service.B2bCustomerService;
import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.entity.FollowRecord;
import com.aike.crm.security.AuthUser;
import com.aike.crm.security.Roles;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/b2b/customers")
@RequiredArgsConstructor
public class B2bCustomerController {

    private final B2bCustomerService customerService;

    @PostMapping
    public ApiResponse<Customer> create(@Valid @RequestBody Customer customer) {
        return ApiResponse.success(customerService.create(customer));
    }

    @GetMapping
    public ApiResponse<Page<Customer>> list(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String emailStatus,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String ownerName,
            @RequestParam(required = false) String dueStatus) {
        return ApiResponse.success(customerService.list(page, size, search, stage, emailStatus, country, ownerName, dueStatus));
    }

    @GetMapping("/duplicates")
    public ApiResponse<List<DuplicateCandidate>> duplicates(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String companyName,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String externalSource,
            @RequestParam(required = false) String externalId,
            @RequestParam(required = false) Long excludeId) {
        return ApiResponse.success(customerService.duplicates(email, companyName, country, externalSource, externalId, excludeId));
    }

    @GetMapping("/{id}")
    public ApiResponse<Customer> get(@PathVariable Long id) {
        return ApiResponse.success(customerService.get(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<Customer> update(@PathVariable Long id, @Valid @RequestBody Customer customer) {
        return ApiResponse.success(customerService.update(id, customer));
    }

    @PatchMapping("/{id}/stage")
    public ApiResponse<Customer> changeStage(@PathVariable Long id,
                                             @Valid @RequestBody StageChangeRequest request,
                                             Authentication authentication) {
        return ApiResponse.success(customerService.changeStage(id, request, actor(authentication)));
    }

    @GetMapping("/{id}/timeline")
    public ApiResponse<List<TimelineItem>> timeline(@PathVariable Long id) {
        return ApiResponse.success(customerService.timeline(id));
    }

    @PostMapping("/{id}/email-events")
    public ApiResponse<EmailEvent> addEmailEvent(@PathVariable Long id,
                                                 @Valid @RequestBody EmailEventRequest request) {
        return ApiResponse.success(customerService.addEmailEvent(id, request));
    }

    @GetMapping("/{id}/email-events")
    public ApiResponse<List<EmailEvent>> emailEvents(@PathVariable Long id) {
        return ApiResponse.success(customerService.emailEvents(id));
    }

    @PostMapping("/{id}/follow-ups")
    public ApiResponse<FollowRecord> addFollowUp(@PathVariable Long id,
                                                  @Valid @RequestBody FollowUpRequest request,
                                                  Authentication authentication) {
        return ApiResponse.success(customerService.addFollowUp(id, request, actor(authentication)));
    }

    @GetMapping("/{id}/follow-ups")
    public ApiResponse<List<FollowRecord>> followUps(@PathVariable Long id) {
        return ApiResponse.success(customerService.followUps(id));
    }

    @PostMapping("/{id}/merge")
    public ApiResponse<Customer> merge(@PathVariable Long id,
                                       @Valid @RequestBody MergeRequest request,
                                       Authentication authentication) {
        AuthUser user = requireAdmin(authentication);
        if (!Boolean.TRUE.equals(request.confirm())) {
            throw new BusinessException(400, "合并必须显式确认");
        }
        return ApiResponse.success(customerService.merge(id, request.targetId(), user.username(), request.note()));
    }

    private AuthUser requireAdmin(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthUser user)
                || !Roles.ADMIN.equals(user.role())) {
            throw new BusinessException(403, "仅管理员可合并客户");
        }
        return user;
    }

    private String actor(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthUser user) {
            return user.realName() == null || user.realName().isBlank() ? user.username() : user.realName();
        }
        return "system";
    }
}
