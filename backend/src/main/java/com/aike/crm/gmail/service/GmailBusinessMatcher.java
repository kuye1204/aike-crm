package com.aike.crm.gmail.service;

import com.aike.crm.b2b.B2bConstants;
import com.aike.crm.b2b.B2bNormalizer;
import com.aike.crm.b2b.EmailEvent;
import com.aike.crm.b2b.mapper.EmailEventMapper;
import com.aike.crm.entity.Customer;
import com.aike.crm.gmail.GmailProperties;
import com.aike.crm.mapper.CustomerMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class GmailBusinessMatcher {

    public record MatchResult(Long customerId, String matchStatus, boolean needsReview, String reason) {
    }

    private final CustomerMapper customerMapper;
    private final EmailEventMapper emailEventMapper;
    private final GmailProperties properties;

    public MatchResult match(GmailMessageClassifier.Classification classification) {
        String type = classification.type();
        if ("AUTO_REPLY".equals(type)) {
            return new MatchResult(null, "IGNORED", true, "自动回复/营销回执，不推断合作意向");
        }
        if ("BOUNCED".equals(type)) {
            if (classification.failedRecipient() == null) {
                return new MatchResult(null, "NEEDS_REVIEW", true, "退信缺少明确失败收件人");
            }
            return exact(classification.failedRecipient(), "退信失败收件人精确匹配");
        }
        if ("SENT".equals(type)) {
            if (classification.toEmail() == null) {
                return new MatchResult(null, "NEEDS_REVIEW", true, "发件缺少收件人");
            }
            return exact(classification.toEmail(), "发件收件人精确匹配");
        }

        // Inbound: thread mapping is the strongest automatic association.
        MatchResult byThread = byThread(classification.threadId());
        if (byThread.customerId() != null) {
            return byThread;
        }
        MatchResult byExact = exact(classification.fromEmail(), "收到邮件，发件人精确匹配");
        if (byExact.customerId() != null) {
            return new MatchResult(byExact.customerId(), "NEEDS_REVIEW", true,
                    "发件人精确匹配，但缺少可确认的回复 thread 证据");
        }
        MatchResult byDomain = approvedDomainCandidate(classification.fromEmail());
        if (byDomain != null) return byDomain;
        return new MatchResult(null, "NEEDS_REVIEW", true, "无法确认客户，需人工关联");
    }

    private MatchResult exact(String email, String reason) {
        String normalized = B2bNormalizer.email(email);
        if (normalized == null) {
            return new MatchResult(null, "NEEDS_REVIEW", true, "缺少可匹配邮箱");
        }
        List<Customer> matches = customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getBusinessType, B2bConstants.BUSINESS_TYPE_B2B)
                .isNull(Customer::getMergedIntoId)
                .eq(Customer::getNormalizedEmail, normalized)
                .last("LIMIT 3"));
        if (matches.size() == 1) {
            return new MatchResult(matches.get(0).getId(), "MATCHED", false, reason);
        }
        if (matches.size() > 1) {
            return new MatchResult(null, "NEEDS_REVIEW", true, "同一邮箱命中多个 B2B 客户，禁止自动指派");
        }
        return new MatchResult(null, "UNMATCHED", false, "精确邮箱未命中客户");
    }

    private MatchResult byThread(String threadId) {
        if (threadId == null || threadId.isBlank()) return new MatchResult(null, "UNMATCHED", false, "无 thread");
        List<EmailEvent> prior = emailEventMapper.selectList(new LambdaQueryWrapper<EmailEvent>()
                .eq(EmailEvent::getThreadId, threadId)
                .eq(EmailEvent::getDirection, "OUTBOUND")
                .isNotNull(EmailEvent::getCustomerId)
                .orderByDesc(EmailEvent::getOccurredAt));
        List<Long> ids = prior.stream().map(EmailEvent::getCustomerId).distinct().toList();
        if (ids.size() == 1) {
            return new MatchResult(ids.get(0), "MATCHED", false, "thread 已关联客户");
        }
        if (ids.size() > 1) {
            return new MatchResult(null, "NEEDS_REVIEW", true, "同一 thread 关联多个客户");
        }
        return new MatchResult(null, "UNMATCHED", false, "thread 未关联客户");
    }

    private MatchResult approvedDomainCandidate(String email) {
        if (email == null) return null;
        int at = email.lastIndexOf('@');
        if (at < 0 || at == email.length() - 1) return null;
        String domain = email.substring(at + 1).toLowerCase(Locale.ROOT);
        boolean approved = properties.getApprovedDomains() != null
                && properties.getApprovedDomains().stream().anyMatch(item -> domain.equalsIgnoreCase(item));
        if (!approved) return null;
        List<Customer> matches = customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getBusinessType, B2bConstants.BUSINESS_TYPE_B2B)
                .isNull(Customer::getMergedIntoId)
                .like(Customer::getEmail, "@" + domain)
                .last("LIMIT 3"));
        if (matches.size() == 1) {
            return new MatchResult(null, "DOMAIN_CANDIDATE", true, "批准域名候选，需人工确认");
        }
        return new MatchResult(null, "NEEDS_REVIEW", true, "批准域名命中多个客户");
    }
}
