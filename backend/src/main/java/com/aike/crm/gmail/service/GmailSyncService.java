package com.aike.crm.gmail.service;

import com.aike.crm.b2b.EmailEvent;
import com.aike.crm.b2b.mapper.EmailEventMapper;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.gmail.GmailAccount;
import com.aike.crm.gmail.GmailProperties;
import com.aike.crm.gmail.GmailSyncLog;
import com.aike.crm.gmail.client.GmailApiException;
import com.aike.crm.gmail.client.GmailBatch;
import com.aike.crm.gmail.client.GmailClient;
import com.aike.crm.gmail.client.GmailMessage;
import com.aike.crm.gmail.client.GmailApiException;
import com.aike.crm.gmail.dto.GmailSinglePreview;
import com.aike.crm.gmail.dto.GmailSyncResult;
import com.aike.crm.gmail.mapper.GmailAccountMapper;
import com.aike.crm.gmail.mapper.GmailSyncLogMapper;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.security.AuthUser;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class GmailSyncService {

    private static final Logger log = LoggerFactory.getLogger(GmailSyncService.class);

    private final GmailOAuthService oauthService;
    private final GmailClient gmailClient;
    private final GmailProperties properties;
    private final EmailEventMapper eventMapper;
    private final CustomerMapper customerMapper;
    private final GmailSyncLogMapper syncLogMapper;
    private final GmailAccountMapper accountMapper;
    private final GmailMessageClassifier classifier = new GmailMessageClassifier();
    private final GmailBusinessMatcher matcher;

    public GmailSyncResult sync(AuthUser actor) {
        GmailAccount account = oauthService.currentAccount();
        if (account == null || "DISCONNECTED".equals(account.getStatus())) {
            throw new BusinessException(400, "Gmail 尚未连接");
        }
        if ("REAUTH_REQUIRED".equals(account.getStatus())) {
            throw new BusinessException(401, "Gmail 授权已失效，请重新连接");
        }

        GmailSyncLog log = startLog(account);
        int fetched = 0;
        int inserted = 0;
        int needsReview = 0;
        try {
            String access = oauthService.accessToken(account);
            String labelId = account.getLabelId();
            if (labelId == null || labelId.isBlank()) {
                labelId = gmailClient.labelId(access, account.getLabelName());
                if (labelId == null) {
                    account.setStatus("NEEDS_LABEL");
                    account.setLastError("标签 " + account.getLabelName() + " 不存在");
                    accountMapper.updateById(account);
                    throw new BusinessException(400, "Gmail 标签不存在：" + account.getLabelName());
                }
                account.setLabelId(labelId);
            }

            int limit = Math.min(Math.max(properties.getMaxResults(), 1), 100);
            GmailBatch batch;
            boolean initialLabelScan = account.getHistoryId() == null || !Boolean.TRUE.equals(account.getLabelInitialized());
            try {
                // A history cursor can predate label creation/application. The first
                // scoped sync must list the configured label instead.
                batch = initialLabelScan
                        ? gmailClient.fetch(access, labelId, null, limit)
                        : gmailClient.fetch(access, labelId, account.getHistoryId(), limit);
            } catch (GmailApiException exception) {
                if (!exception.historyExpired()) throw exception;
                // Restricted rebuild: only the configured Gmail label, never the whole mailbox.
                batch = gmailClient.fetch(access, labelId, null, limit);
            }

            for (GmailMessage message : batch.messages()) {
                fetched++;
                IngestResult result = ingest(account, message);
                if (result.inserted()) inserted++;
                if (result.needsReview()) needsReview++;
            }

            account.setHistoryId(batch.nextHistoryId() == null ? account.getHistoryId() : batch.nextHistoryId());
            account.setLastSyncAt(LocalDateTime.now());
            account.setLastError(null);
            account.setStatus("CONNECTED");
            account.setLabelInitialized(true);
            accountMapper.update(null, new LambdaUpdateWrapper<GmailAccount>()
                    .eq(GmailAccount::getId, account.getId())
                    .set(GmailAccount::getStatus, "CONNECTED")
                    .set(GmailAccount::getLastError, null)
                    .set(GmailAccount::getHistoryId, account.getHistoryId())
                    .set(GmailAccount::getLastSyncAt, account.getLastSyncAt())
                    .set(GmailAccount::getLabelInitialized, true));
            finishLog(log, "SUCCESS", fetched, inserted, needsReview, account.getHistoryId(), null, null);
            return new GmailSyncResult(fetched, inserted, needsReview, "SUCCESS", "同步完成");
        } catch (BusinessException exception) {
            finishLog(log, "FAILED", fetched, inserted, needsReview, account.getHistoryId(),
                    String.valueOf(exception.getCode()), exception.getMessage());
            throw exception;
        } catch (GmailApiException exception) {
            if (exception.status() == 401) {
                oauthService.markReauth(account, "Gmail 授权已失效");
            } else {
                account.setLastError(exception.errorCode());
                accountMapper.updateById(account);
            }
            finishLog(log, "FAILED", fetched, inserted, needsReview, account.getHistoryId(),
                    exception.errorCode(), exception.getMessage());
            throw new BusinessException(exception.status() == 401 ? 401 : 502,
                    exception.status() == 401 ? "Gmail 授权已失效，请重新连接" : "Gmail API 暂不可用");
        } catch (Exception exception) {
            GmailSyncService.log.error("Gmail sync failed: {}", exception.getClass().getSimpleName());
            finishLog(log, "FAILED", fetched, inserted, needsReview, account.getHistoryId(),
                    "sync_failed", "Gmail 同步失败");
            throw new BusinessException(500, "Gmail 同步失败");
        }
    }

    public GmailSinglePreview previewSingle(String messageId) {
        Target target = loadSingle(messageId);
        return toPreview(target, true);
    }

    public GmailSinglePreview syncSingle(String messageId) {
        Target target = loadSingle(messageId);
        if (target.existing() != null) {
            return toPreview(target, true);
        }
        IngestResult result = ingest(target.account(), target.message());
        return new GmailSinglePreview(
                target.message().id(),
                target.account().getEmail(),
                target.classified().fromEmail(),
                target.classified().toEmail(),
                header(target.message(), "Subject"),
                target.message().labelIds(),
                target.account().getLabelName(),
                true,
                target.classified().direction(),
                target.classified().type(),
                result.inserted(),
                null);
    }

    private GmailSinglePreview toPreview(Target target, boolean wouldInsert) {
        return new GmailSinglePreview(
                target.message().id(),
                target.account().getEmail(),
                target.classified().fromEmail(),
                target.classified().toEmail(),
                header(target.message(), "Subject"),
                target.message().labelIds(),
                target.account().getLabelName(),
                true,
                target.classified().direction(),
                target.classified().type(),
                wouldInsert && target.existing() == null,
                target.existing() == null ? null : target.existing().getId());
    }

    private Target loadSingle(String messageId) {
        if (messageId == null || messageId.isBlank()) {
            throw new BusinessException(400, "messageId 不能为空");
        }
        GmailAccount account = oauthService.currentAccount();
        if (account == null || "DISCONNECTED".equals(account.getStatus())) {
            throw new BusinessException(400, "Gmail 尚未连接");
        }
        if (account.getLabelId() == null || account.getLabelId().isBlank()) {
            throw new BusinessException(400, "AIKE-B2B 标签未初始化");
        }
        GmailMessage message;
        try {
            String access = oauthService.accessToken(account);
            message = gmailClient.fetchMessage(access, messageId.trim());
        } catch (GmailApiException exception) {
            throw new BusinessException(exception.status() == 404 ? 404 : 502,
                    exception.status() == 404 ? "指定 Gmail Message ID 不存在" : "Gmail 元数据读取失败");
        }
        if (message == null) throw new BusinessException(404, "指定 Gmail Message ID 不存在");
        boolean labelMatched = message.labelIds() != null && message.labelIds().contains(account.getLabelId());
        if (!labelMatched) throw new BusinessException(400, "指定邮件不在 AIKE-B2B 标签内");
        GmailMessageClassifier.Classification classified = classifier.classify(message, account.getEmail());
        if (!"INBOUND".equals(classified.type()) || !"INBOUND".equals(classified.direction())) {
            throw new BusinessException(400, "指定邮件不是入站 INBOUND 邮件");
        }
        if (classified.toEmail() == null || !account.getEmail().equalsIgnoreCase(classified.toEmail())) {
            throw new BusinessException(400, "指定邮件不属于已授权收件账号");
        }
        String source = "gmail:" + account.getId();
        EmailEvent existing = eventMapper.selectOne(new LambdaQueryWrapper<EmailEvent>()
                .eq(EmailEvent::getExternalSource, source)
                .eq(EmailEvent::getExternalMessageId, message.id())
                .last("LIMIT 1"));
        return new Target(account, message, classified, existing);
    }

    private String header(GmailMessage message, String name) {
        if (message.headers() == null) return "";
        return message.headers().entrySet().stream()
                .filter(e -> e.getKey().equalsIgnoreCase(name))
                .map(java.util.Map.Entry::getValue)
                .findFirst().orElse("");
    }

    private record Target(GmailAccount account, GmailMessage message,
                          GmailMessageClassifier.Classification classified, EmailEvent existing) {}
    private IngestResult ingest(GmailAccount account, GmailMessage message) {
        String externalSource = "gmail:" + account.getId();
        EmailEvent existing = eventMapper.selectOne(new LambdaQueryWrapper<EmailEvent>()
                .eq(EmailEvent::getExternalSource, externalSource)
                .eq(EmailEvent::getExternalMessageId, message.id())
                .last("LIMIT 1"));
        if (existing != null) {
            existing.setLastSeenAt(LocalDateTime.now());
            eventMapper.updateById(existing);
            return new IngestResult(false, Boolean.TRUE.equals(existing.getNeedsReview()));
        }

        GmailMessageClassifier.Classification classified = classifier.classify(message, account.getEmail());
        GmailBusinessMatcher.MatchResult matched = matcher.match(classified);
        EventState state = stateFor(classified, matched);

        EmailEvent event = new EmailEvent();
        event.setCustomerId(matched.customerId());
        event.setExternalSource(externalSource);
        event.setExternalMessageId(message.id());
        event.setThreadId(classified.threadId());
        event.setDirection(classified.direction());
        event.setEmailStatus(state.emailStatus);
        event.setOccurredAt(classified.occurredAt());
        event.setProvider("GMAIL");
        event.setAccountEmail(account.getEmail());
        event.setFromEmail(classified.fromEmail());
        event.setToEmail("BOUNCED".equals(classified.type()) && classified.failedRecipient() != null
                ? classified.failedRecipient() : classified.toEmail());
        event.setEventType(state.eventType);
        event.setSyncState(state.syncState);
        event.setSource("GMAIL");
        event.setSubject(header(message, "Subject"));
        event.setLastSeenAt(LocalDateTime.now());
        event.setNeedsReview(state.needsReview);
        event.setMatchStatus(matched.matchStatus());
        event.setDeliveryStatus(state.deliveryStatus);
        eventMapper.insert(event);
        if (matched.customerId() != null) {
            applyCustomerEmailState(matched.customerId(), state, classified.occurredAt());
        }
        return new IngestResult(true, state.needsReview());
    }

    private EventState stateFor(GmailMessageClassifier.Classification classified,
                                GmailBusinessMatcher.MatchResult matched) {
        return switch (classified.type()) {
            case "SENT" -> new EventState("SENT", "SENT", "UNKNOWN",
                    matched.customerId() == null ? "NEEDS_REVIEW" : "SYNCED",
                    matched.customerId() == null);
            case "BOUNCED" -> new EventState("BOUNCED", "BOUNCED", "BOUNCED",
                    matched.customerId() == null ? "NEEDS_REVIEW" : "SYNCED",
                    matched.customerId() == null);
            case "AUTO_REPLY" -> new EventState("UNKNOWN", "AUTO_REPLY", "UNKNOWN", "IGNORED", false);
            case "INBOUND" -> matched.customerId() != null && "MATCHED".equals(matched.matchStatus())
                    ? new EventState("REPLIED", "REPLIED", "REPLIED", "SYNCED", false)
                    : new EventState("UNKNOWN", "INBOUND", "UNKNOWN", "NEEDS_REVIEW", true);
            default -> new EventState("UNKNOWN", "UNKNOWN", "UNKNOWN", "NEEDS_REVIEW", true);
        };
    }

    private void applyCustomerEmailState(Long customerId, EventState state, LocalDateTime occurredAt) {
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null) return;
        if (customer.getLastContactAt() != null && occurredAt.isBefore(customer.getLastContactAt())) return;
        customerMapper.update(null, new LambdaUpdateWrapper<Customer>()
                .eq(Customer::getId, customerId)
                .set(Customer::getEmailStatus, state.emailStatus)
                .set(Customer::getLastContactAt, occurredAt)
                .set(Customer::getUpdatedAt, LocalDateTime.now()));
    }

    private GmailSyncLog startLog(GmailAccount account) {
        GmailSyncLog log = new GmailSyncLog();
        log.setAccountId(account.getId());
        log.setStartedAt(LocalDateTime.now());
        log.setStatus("RUNNING");
        log.setFetched(0);
        log.setInserted(0);
        log.setNeedsReview(0);
        log.setHistoryId(account.getHistoryId());
        syncLogMapper.insert(log);
        return log;
    }

    private void finishLog(GmailSyncLog log, String status, int fetched, int inserted, int needsReview,
                           String historyId, String errorCode, String errorMessage) {
        log.setStatus(status);
        log.setFinishedAt(LocalDateTime.now());
        log.setFetched(fetched);
        log.setInserted(inserted);
        log.setNeedsReview(needsReview);
        log.setHistoryId(historyId);
        log.setErrorCode(errorCode);
        log.setErrorMessage(errorMessage);
        syncLogMapper.updateById(log);
    }

    private record EventState(String emailStatus, String eventType, String deliveryStatus,
                              String syncState, boolean needsReview) {
    }

    private record IngestResult(boolean inserted, boolean needsReview) {
    }
}
