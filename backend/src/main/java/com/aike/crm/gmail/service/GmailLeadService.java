package com.aike.crm.gmail.service;

import com.aike.crm.b2b.B2bConstants;
import com.aike.crm.b2b.B2bNormalizer;
import com.aike.crm.b2b.EmailEvent;
import com.aike.crm.b2b.EmailEventAudit;
import com.aike.crm.b2b.mapper.EmailEventAuditMapper;
import com.aike.crm.b2b.mapper.EmailEventMapper;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.gmail.dto.GmailCandidate;
import com.aike.crm.gmail.dto.GmailLeadCreateRequest;
import com.aike.crm.gmail.dto.GmailLeadCreateResult;
import com.aike.crm.gmail.dto.GmailLeadSuggestion;
import com.aike.crm.mapper.CustomerMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class GmailLeadService {

    private static final String GMAIL_SOURCE = "GMAIL";
    private static final String TEST_MARKER = "[TEST]";
    private static final Map<String, Object> EMAIL_LOCKS = new ConcurrentHashMap<>();

    private final EmailEventMapper eventMapper;
    private final EmailEventAuditMapper auditMapper;
    private final CustomerMapper customerMapper;
    private final PlatformTransactionManager transactionManager;

    public GmailLeadSuggestion suggestion(Long eventId) {
        EmailEvent event = requireEvent(eventId);
        return new GmailLeadSuggestion(trimToNull(event.getFromEmail()), event.getSubject(), isTestProtected(event));
    }

    public GmailLeadCreateResult createLead(Long eventId, GmailLeadCreateRequest request, String actor) {
        String normalizedEmail = B2bNormalizer.email(request.email());
        if (normalizedEmail == null) {
            throw new BusinessException(400, "邮箱不能为空");
        }
        Object lock = EMAIL_LOCKS.computeIfAbsent(normalizedEmail, key -> new Object());
        synchronized (lock) {
            TransactionTemplate template = new TransactionTemplate(transactionManager);
            GmailLeadCreateResult result = template.execute(status ->
                    createLeadInTransaction(eventId, request, normalizedEmail, actor));
            if (result == null) {
                throw new BusinessException(500, "创建客户失败");
            }
            return result;
        }
    }

    private GmailLeadCreateResult createLeadInTransaction(Long eventId, GmailLeadCreateRequest request,
                                                           String normalizedEmail, String actor) {
        EmailEvent before = eventMapper.lockById(eventId);
        if (before == null || !GMAIL_SOURCE.equals(before.getSource())) {
            throw new BusinessException(404, "Gmail 事件不存在");
        }
        if (isTestProtected(before)) {
            throw new BusinessException(400, "测试邮件禁止创建实际客户");
        }
        if (!Boolean.TRUE.equals(before.getNeedsReview())) {
            if (before.getCustomerId() != null) {
                Customer existing = customerMapper.selectById(before.getCustomerId());
                return new GmailLeadCreateResult("ALREADY_LINKED", before.getCustomerId(),
                        existing == null ? null : existing.getCustomerName(), List.of());
            }
            throw new BusinessException(409, "该邮件已审核，不能再创建潜在客户");
        }

        List<Customer> duplicateCustomers = findDuplicates(normalizedEmail, request.email());
        if (!duplicateCustomers.isEmpty()) {
            List<GmailCandidate> candidates = duplicateCustomers.stream()
                    .map(customer -> new GmailCandidate(customer.getId(), customer.getCustomerName(),
                            mask(customer.getEmail()), customer.getCountry(), customer.getPipelineStage()))
                    .toList();
            return new GmailLeadCreateResult("DUPLICATE", null, null, candidates);
        }

        String beforeState = state(before);
        Customer customer = new Customer();
        customer.setCustomerName(request.customerName().trim());
        customer.setContactName(trimToNull(request.contactName()));
        customer.setPhone(trimToNull(request.phone()));
        customer.setEmail(trimToNull(request.email()));
        customer.setCountry(trimToNull(request.country()));
        customer.setSource("Gmail");
        customer.setLevel(trimToNull(request.customerType()));
        customer.setRemark(trimToNull(request.remark()));
        customer.setBusinessType(B2bConstants.BUSINESS_TYPE_B2B);
        customer.setPipelineStage(safeStage(request.pipelineStage()));
        customer.setEmailStatus(B2bConstants.EMAIL_NOT_CONTACTED);
        customer.setOwnerName(trimToNull(actor));
        customer.setExternalSource(GMAIL_SOURCE);
        customer.setExternalId(trimToNull(before.getExternalMessageId()));
        customer.setNormalizedEmail(normalizedEmail);
        customer.setNormalizedCompany(B2bNormalizer.company(request.customerName()));
        customer.setMergedIntoId(null);
        customer.setLastContactAt(null);
        customerMapper.insert(customer);

        eventMapper.update(null, new LambdaUpdateWrapper<EmailEvent>()
                .eq(EmailEvent::getId, eventId)
                .set(EmailEvent::getCustomerId, customer.getId())
                .set(EmailEvent::getMatchStatus, "MANUAL")
                .set(EmailEvent::getNeedsReview, false)
                .set(EmailEvent::getSyncState, "SYNCED")
                .set(EmailEvent::getLinkedBy, actor)
                .set(EmailEvent::getLinkedAt, LocalDateTime.now()));

        EmailEvent after = eventMapper.selectById(eventId);
        String afterState = state(after)
                + ";customerId=" + customer.getId()
                + ";customerName=" + customer.getCustomerName()
                + ";source=Gmail";
        audit(eventId, "CREATE_LEAD", actor, beforeState, afterState);
        return new GmailLeadCreateResult("CREATED", customer.getId(), customer.getCustomerName(), List.of());
    }

    private List<Customer> findDuplicates(String normalizedEmail, String rawEmail) {
        String email = trimToNull(rawEmail);
        List<Customer> candidates = customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getBusinessType, B2bConstants.BUSINESS_TYPE_B2B)
                .isNull(Customer::getMergedIntoId)
                .and(w -> w.eq(Customer::getNormalizedEmail, normalizedEmail)
                        .or(email != null, q -> q.eq(Customer::getEmail, email)))
                .orderByAsc(Customer::getId)
                .last("LIMIT 20"));
        Map<Long, Customer> distinct = new LinkedHashMap<>();
        for (Customer candidate : candidates) {
            distinct.putIfAbsent(candidate.getId(), candidate);
        }
        return List.copyOf(distinct.values());
    }

    private EmailEvent requireEvent(Long eventId) {
        EmailEvent event = eventMapper.selectById(eventId);
        if (event == null || !GMAIL_SOURCE.equals(event.getSource())) {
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

    private String safeStage(String value) {
        try {
            return B2bConstants.stage(value);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(400, "不支持的客户意向");
        }
    }

    private boolean isTestProtected(EmailEvent event) {
        return event.getSubject() != null
                && event.getSubject().toUpperCase(Locale.ROOT).contains(TEST_MARKER);
    }

    private String state(EmailEvent event) {
        return "customerId=" + event.getCustomerId()
                + ";matchStatus=" + event.getMatchStatus()
                + ";needsReview=" + event.getNeedsReview()
                + ";syncState=" + event.getSyncState();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
