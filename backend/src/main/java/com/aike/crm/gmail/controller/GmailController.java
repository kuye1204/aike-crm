package com.aike.crm.gmail.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.gmail.GmailSyncLog;
import com.aike.crm.gmail.dto.GmailDiagnostic;
import com.aike.crm.gmail.dto.GmailCandidate;
import com.aike.crm.gmail.dto.GmailEventView;
import com.aike.crm.gmail.dto.GmailLeadCreateRequest;
import com.aike.crm.gmail.dto.GmailLeadCreateResult;
import com.aike.crm.gmail.dto.GmailLeadSuggestion;
import com.aike.crm.gmail.dto.GmailLinkRequest;
import com.aike.crm.gmail.dto.GmailSinglePreview;
import com.aike.crm.gmail.dto.GmailSingleSyncRequest;
import com.aike.crm.gmail.dto.GmailOAuthStart;
import com.aike.crm.gmail.dto.GmailStatus;
import com.aike.crm.gmail.dto.GmailSyncResult;
import com.aike.crm.gmail.service.GmailDiagnosticsService;
import com.aike.crm.gmail.service.GmailEventService;
import com.aike.crm.gmail.service.GmailLeadService;
import com.aike.crm.gmail.service.GmailOAuthService;
import com.aike.crm.gmail.service.GmailSyncService;
import com.aike.crm.security.AuthUser;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/gmail")
@RequiredArgsConstructor
public class GmailController {

    private final GmailOAuthService oauthService;
    private final GmailDiagnosticsService diagnosticsService;
    private final GmailSyncService syncService;
    private final GmailEventService eventService;
    private final GmailLeadService leadService;

    @GetMapping("/status")
    public ApiResponse<GmailStatus> status() {
        return ApiResponse.success(oauthService.status());
    }

    @GetMapping("/oauth/start")
    public ApiResponse<GmailOAuthStart> start(Authentication authentication) {
        return ApiResponse.success(oauthService.start(actor(authentication)));
    }

    @GetMapping("/oauth/callback")
    public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
                                         @RequestParam(required = false) String state,
                                         @RequestParam(required = false) String error) {
        String target = oauthService.callback(code, state, error);
        return ResponseEntity.status(302).location(URI.create(target)).build();
    }

    @PostMapping("/mock/connect")
    public ApiResponse<GmailStatus> mockConnect(Authentication authentication) {
        return ApiResponse.success(oauthService.mockConnect(actor(authentication)));
    }

    @GetMapping("/diagnostics")
    public ApiResponse<GmailDiagnostic> diagnostics() {
        return ApiResponse.success(diagnosticsService.diagnose());
    }

    @PostMapping("/sync")
    public ApiResponse<GmailSyncResult> sync(Authentication authentication) {
        return ApiResponse.success(syncService.sync(actor(authentication)));
    }

    @PostMapping("/disconnect")
    public ApiResponse<GmailStatus> disconnect(Authentication authentication) {
        return ApiResponse.success(oauthService.disconnect(actor(authentication)));
    }

    @PostMapping("/sync-message/dry-run")
    public ApiResponse<GmailSinglePreview> dryRunSingleMessage(
            @Valid @RequestBody GmailSingleSyncRequest request) {
        return ApiResponse.success(syncService.previewSingle(request.getMessageId()));
    }

    @PostMapping("/sync-message")
    public ApiResponse<GmailSinglePreview> syncSingleMessage(
            @Valid @RequestBody GmailSingleSyncRequest request,
            Authentication authentication) {
        return ApiResponse.success(syncService.syncSingle(request.getMessageId()));
    }
    @GetMapping("/events")
    public ApiResponse<Page<GmailEventView>> events(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Boolean needsReview,
            @RequestParam(required = false) String emailStatus,
            @RequestParam(required = false) Long customerId) {
        return ApiResponse.success(eventService.list(page, size, needsReview, emailStatus, customerId));
    }

    @GetMapping("/events/{id}/metadata")
    public ApiResponse<GmailEventView> metadata(@PathVariable Long id) {
        return ApiResponse.success(eventService.metadata(id));
    }

    @GetMapping("/events/{id}/lead-suggestion")
    public ApiResponse<GmailLeadSuggestion> leadSuggestion(@PathVariable Long id) {
        return ApiResponse.success(leadService.suggestion(id));
    }

    @PostMapping("/events/{id}/create-lead")
    public ApiResponse<GmailLeadCreateResult> createLead(@PathVariable Long id,
                                                         @Valid @RequestBody GmailLeadCreateRequest request,
                                                         Authentication authentication) {
        return ApiResponse.success(leadService.createLead(id, request, actor(authentication).username()));
    }
    @GetMapping("/events/{id}/candidates")
    public ApiResponse<List<GmailCandidate>> candidates(@PathVariable Long id) {
        return ApiResponse.success(eventService.candidates(id));
    }

    @PostMapping("/events/{id}/defer")
    public ApiResponse<GmailEventView> defer(@PathVariable Long id, Authentication authentication) {
        return ApiResponse.success(eventService.defer(id, actor(authentication).username()));
    }

    @PostMapping("/events/{id}/non-business")
    public ApiResponse<GmailEventView> nonBusiness(@PathVariable Long id, Authentication authentication) {
        return ApiResponse.success(eventService.nonBusiness(id, actor(authentication).username()));
    }
    @PostMapping("/events/{id}/link")
    public ApiResponse<GmailEventView> link(@PathVariable Long id,
                                            @Valid @RequestBody GmailLinkRequest request,
                                            Authentication authentication) {
        return ApiResponse.success(eventService.link(id, request.customerId(), actor(authentication).username()));
    }

    @GetMapping("/sync-logs")
    public ApiResponse<List<GmailSyncLog>> syncLogs() {
        return ApiResponse.success(eventService.syncLogs());
    }

    private AuthUser actor(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthUser user) {
            return user;
        }
        return new AuthUser(null, "system", "system", "EMPLOYEE");
    }
}

