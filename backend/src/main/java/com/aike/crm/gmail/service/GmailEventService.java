package com.aike.crm.gmail.service;

import com.aike.crm.b2b.B2bConstants;
import com.aike.crm.b2b.B2bNormalizer;
import com.aike.crm.b2b.EmailEvent;
import com.aike.crm.b2b.EmailEventAudit;
import com.aike.crm.b2b.mapper.EmailEventAuditMapper;
import com.aike.crm.b2b.mapper.EmailEventMapper;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.gmail.GmailSyncLog;
import com.aike.crm.gmail.dto.GmailCandidate;
import com.aike.crm.gmail.dto.GmailEventView;
import com.aike.crm.gmail.mapper.GmailSyncLogMapper;
import com.aike.crm.mapper.CustomerMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GmailEventService {

    private final EmailEventMapper eventMapper;
    private final EmailEventAuditMapper auditMapper;
    private final CustomerMapper customerMapper;
    private final GmailSyncLogMapper syncLogMapper;

    public Page<GmailEventView> list(long page, long size, Boolean needsReview, String emailStatus, Long customerId) {
        if (page < 1 || size < 1 || size > 100) {
            throw new BusinessException(400, "分页参数不正确，每页最多 100 条");
        }
        Page<EmailEvent> result = eventMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<EmailEvent>()
                        .eq(EmailEvent::getSource, "GMAIL")
                        .eq(needsReview != null, EmailEvent::getNeedsReview, needsReview)
                        .eq(emailStatus != null && !emailStatus.isBlank(), EmailEvent::getEmailStatus, emailStatus)
                        .eq(customerId != null, EmailEvent::getCustomerId, customerId)
                        .orderByDesc(EmailEvent::getOccurredAt)
                        .orderByDesc(EmailEvent::getId));
        Page<GmailEventView> view = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        view.setRecords(result.getRecords().stream().map(this::view).toList());
        return view;
    }

    public GmailEventView metadata(Long id) {
        return view(requireEvent(id));
    }

    public List<GmailCandidate> candidates(Long id) {
        EmailEvent event = requireEvent(id);
        String normalized = B2bNormalizer.email(event.getFromEmail());
        if (normalized == null) return List.of();
        return customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                        .eq(Customer::getBusinessType, B2bConstants.BUSINESS_TYPE_B2B)
                        .isNull(Customer::getMergedIntoId)
                        .and(w -> w.eq(Customer::getNormalizedEmail, normalized)
                                .or().eq(Customer::getEmail, event.getFromEmail()))
                        .orderByAsc(Customer::getId)
                        .last("LIMIT 10"))
                .stream()
                .map(c -> new GmailCandidate(c.getId(), c.getCustomerName(), mask(c.getEmail()),
                        c.getCountry(), c.getPipelineStage()))
                .toList();
    }

    @Transactional
    public GmailEventView link(Long id, Long customerId, String actor) {
        EmailEvent before = eventMapper.lockById(id);
        if (before == null || !"GMAIL".equals(before.getSource())) {
            throw new BusinessException(404, "Gmail 事件不存在");
        }
        if (!Boolean.TRUE.equals(before.getNeedsReview())) {
            if (customerId.equals(before.getCustomerId()) && "MANUAL".equals(before.getMatchStatus())) {
                return view(before);
            }
            throw new BusinessException(409, "该邮件已审核，不能重复关联");
        }
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null || !B2bConstants.BUSINESS_TYPE_B2B.equals(customer.getBusinessType())
                || customer.getMergedIntoId() != null) {
            throw new BusinessException(400, "只能关联未合并的 B2B 客户");
        }
        String beforeState = state(before);
        eventMapper.update(null, new LambdaUpdateWrapper<EmailEvent>()
                .eq(EmailEvent::getId, id)
                .set(EmailEvent::getCustomerId, customerId)
                .set(EmailEvent::getMatchStatus, "MANUAL")
                .set(EmailEvent::getNeedsReview, false)
                .set(EmailEvent::getSyncState, "SYNCED")
                .set(EmailEvent::getLinkedBy, actor)
                .set(EmailEvent::getLinkedAt, LocalDateTime.now()));
        boolean contactState = "SENT".equals(before.getEmailStatus())
                || "BOUNCED".equals(before.getEmailStatus())
                || "FAILED".equals(before.getEmailStatus())
                || "REPLIED".equals(before.getEmailStatus());
        if (contactState && before.getOccurredAt() != null
                && (customer.getLastContactAt() == null || !before.getOccurredAt().isBefore(customer.getLastContactAt()))) {
            customerMapper.update(null, new LambdaUpdateWrapper<Customer>()
                    .eq(Customer::getId, customerId)
                    .set(Customer::getEmailStatus, before.getEmailStatus())
                    .set(Customer::getLastContactAt, before.getOccurredAt())
                    .set(Customer::getUpdatedAt, LocalDateTime.now()));
        }
        EmailEvent after = eventMapper.selectById(id);
        audit(id, "LINK", actor, beforeState, state(after));
        return view(after);
    }

    @Transactional
    public GmailEventView defer(Long id, String actor) {
        EmailEvent before = eventMapper.lockById(id);
        if (before == null || !"GMAIL".equals(before.getSource())) {
            throw new BusinessException(404, "Gmail 事件不存在");
        }
        if ("DEFERRED".equals(before.getMatchStatus()) && Boolean.TRUE.equals(before.getNeedsReview())) {
            return view(before);
        }
        String beforeState = state(before);
        eventMapper.update(null, new LambdaUpdateWrapper<EmailEvent>()
                .eq(EmailEvent::getId, id)
                .set(EmailEvent::getMatchStatus, "DEFERRED")
                .set(EmailEvent::getNeedsReview, true)
                .set(EmailEvent::getSyncState, "NEEDS_REVIEW")
                .set(EmailEvent::getLinkedBy, actor)
                .set(EmailEvent::getLinkedAt, LocalDateTime.now()));
        EmailEvent after = eventMapper.selectById(id);
        audit(id, "DEFER", actor, beforeState, state(after));
        return view(after);
    }

    @Transactional
    public GmailEventView nonBusiness(Long id, String actor) {
        EmailEvent before = eventMapper.lockById(id);
        if (before == null || !"GMAIL".equals(before.getSource())) {
            throw new BusinessException(404, "Gmail 事件不存在");
        }
        if ("NON_BUSINESS".equals(before.getMatchStatus()) && !Boolean.TRUE.equals(before.getNeedsReview())) {
            return view(before);
        }
        String beforeState = state(before);
        eventMapper.update(null, new LambdaUpdateWrapper<EmailEvent>()
                .eq(EmailEvent::getId, id)
                .set(EmailEvent::getMatchStatus, "NON_BUSINESS")
                .set(EmailEvent::getNeedsReview, false)
                .set(EmailEvent::getSyncState, "IGNORED")
                .set(EmailEvent::getLinkedBy, actor)
                .set(EmailEvent::getLinkedAt, LocalDateTime.now()));
        EmailEvent after = eventMapper.selectById(id);
        audit(id, "NON_BUSINESS", actor, beforeState, state(after));
        return view(after);
    }

    public List<GmailSyncLog> syncLogs() {
        return syncLogMapper.selectList(new LambdaQueryWrapper<GmailSyncLog>()
                .orderByDesc(GmailSyncLog::getStartedAt)
                .last("LIMIT 20"));
    }

    private EmailEvent requireEvent(Long id) {
        EmailEvent event = eventMapper.selectById(id);
        if (event == null || !"GMAIL".equals(event.getSource())) {
            throw new BusinessException(404, "Gmail 事件不存在");
        }
        return event;
    }

    private void audit(Long eventId, String action, String actor, String before, String after) {
        EmailEventAudit row = new EmailEventAudit();
        row.setEventId(eventId);
        row.setAction(action);
        row.setActor(actor == null || actor.isBlank() ? "system" : actor);
        row.setBeforeJson(before);
        row.setAfterJson(after);
        auditMapper.insert(row);
    }

    private String state(EmailEvent event) {
        return "customerId=" + event.getCustomerId()
                + ";matchStatus=" + event.getMatchStatus()
                + ";needsReview=" + event.getNeedsReview()
                + ";syncState=" + event.getSyncState();
    }

    private GmailEventView view(EmailEvent event) {
        Customer customer = event.getCustomerId() == null ? null : customerMapper.selectById(event.getCustomerId());
        return new GmailEventView(
                event.getId(),
                event.getCustomerId(),
                customer == null ? null : customer.getCustomerName(),
                event.getProvider(),
                mask(event.getAccountEmail()),
                mask(event.getFromEmail()),
                mask(event.getToEmail()),
                event.getThreadId(),
                event.getExternalMessageId(),
                event.getSubject(),
                event.getDirection(),
                event.getEmailStatus(),
                event.getEventType(),
                event.getSyncState(),
                event.getDeliveryStatus(),
                event.getMatchStatus(),
                event.getNeedsReview(),
                reviewStatus(event),
                event.getOccurredAt(),
                event.getLastSeenAt());
    }

    private String reviewStatus(EmailEvent event) {
        if (Boolean.TRUE.equals(event.getNeedsReview())) {
            return "DEFERRED".equals(event.getMatchStatus()) ? "DEFERRED" : "PENDING_REVIEW";
        }
        if ("NON_BUSINESS".equals(event.getMatchStatus())) return "NON_BUSINESS";
        if (event.getCustomerId() != null) return "LINKED";
        return "UNLINKED";
    }

    static String mask(String email) {
        if (email == null || email.isBlank()) return null;
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        String local = email.substring(0, at);
        String domain = email.substring(at);
        return (local.length() <= 1 ? "*" : local.charAt(0) + "***") + domain;
    }
}