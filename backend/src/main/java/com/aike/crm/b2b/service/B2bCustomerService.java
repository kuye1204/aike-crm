package com.aike.crm.b2b.service;

import com.aike.crm.b2b.B2bConstants;
import com.aike.crm.b2b.B2bNormalizer;
import com.aike.crm.b2b.EmailEvent;
import com.aike.crm.b2b.MergeAudit;
import com.aike.crm.b2b.StageEvent;
import com.aike.crm.b2b.dto.DuplicateCandidate;
import com.aike.crm.b2b.dto.EmailEventRequest;
import com.aike.crm.b2b.dto.FollowUpRequest;
import com.aike.crm.b2b.dto.StageChangeRequest;
import com.aike.crm.b2b.dto.TimelineItem;
import com.aike.crm.b2b.mapper.EmailEventMapper;
import com.aike.crm.b2b.mapper.MergeAuditMapper;
import com.aike.crm.b2b.mapper.StageEventMapper;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Customer;
import com.aike.crm.entity.FollowRecord;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.mapper.FollowRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class B2bCustomerService {

    private final CustomerMapper customerMapper;
    private final FollowRecordMapper followRecordMapper;
    private final EmailEventMapper emailEventMapper;
    private final StageEventMapper stageEventMapper;
    private final MergeAuditMapper mergeAuditMapper;

    @Transactional
    public Customer create(Customer input) {
        requireB2bCompany(input);
        String source = trimToNull(input.getExternalSource());
        String externalId = trimToNull(input.getExternalId());
        if (source != null && externalId != null) {
            Customer existing = customerMapper.selectOne(new LambdaQueryWrapper<Customer>()
                    .eq(Customer::getExternalSource, source)
                    .eq(Customer::getExternalId, externalId)
                    .last("LIMIT 1"));
            if (existing != null) {
                if (existing.getMergedIntoId() != null) {
                    Customer target = customerMapper.selectById(existing.getMergedIntoId());
                    if (target == null || target.getMergedIntoId() != null) {
                        throw new BusinessException(409, "该外部记录已合并，请使用合并后的客户");
                    }
                    return target;
                }
                return existing;
            }
        }

        Customer customer = new Customer();
        copyEditable(input, customer);
        customer.setBusinessType(B2bConstants.BUSINESS_TYPE_B2B);
        customer.setPipelineStage(safeStage(input.getPipelineStage()));
        customer.setEmailStatus(B2bConstants.EMAIL_NOT_CONTACTED);
        customer.setExternalSource(source);
        customer.setExternalId(externalId);
        customer.setMergedIntoId(null);
        customer.setLastContactAt(null);
        refreshNormalized(customer);
        customerMapper.insert(customer);
        recordStage(customer, null, customer.getPipelineStage(), customer.getOwnerName(), "B2B 客户创建");
        return customer;
    }

    @Transactional
    public Customer update(Long id, Customer input) {
        Customer existing = requireB2b(id);
        if (existing.getMergedIntoId() != null) {
            throw new BusinessException(409, "已合并客户不能再编辑");
        }
        if (input.getCustomerName() == null || input.getCustomerName().isBlank()) {
            throw new BusinessException(400, "公司名称不能为空");
        }
        Customer update = new Customer();
        update.setId(id);
        copyEditable(input, update);
        refreshNormalized(update);
        customerMapper.updateById(update);
        return customerMapper.selectById(id);
    }

    public Page<Customer> list(long page, long size, String search, String stage, String emailStatus,
                                String country, String ownerName, String dueStatus) {
        if (page < 1 || size < 1 || size > 100) {
            throw new BusinessException(400, "分页参数不正确，每页最多 100 条");
        }
        String safeStage = stage == null || stage.isBlank() ? null : safeStage(stage);
        String safeEmailStatus = emailStatus == null || emailStatus.isBlank() ? null : safeEmailStatus(emailStatus);
        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<Customer>()
                .eq(Customer::getBusinessType, B2bConstants.BUSINESS_TYPE_B2B)
                .isNull(Customer::getMergedIntoId)
                .and(search != null && !search.isBlank(), q -> q.like(Customer::getCustomerName, search)
                        .or().like(Customer::getEmail, search)
                        .or().like(Customer::getContactName, search)
                        .or().like(Customer::getPublicContactChannel, search))
                .eq(safeStage != null, Customer::getPipelineStage, safeStage)
                .eq(safeEmailStatus != null, Customer::getEmailStatus, safeEmailStatus)
                .eq(country != null && !country.isBlank(), Customer::getCountry, country)
                .eq(ownerName != null && !ownerName.isBlank(), Customer::getOwnerName, ownerName)
                .orderByDesc(Customer::getUpdatedAt)
                .orderByDesc(Customer::getId);

        List<Long> dueCustomerIds = dueCustomerIds(dueStatus);
        if (dueCustomerIds != null) {
            if (dueCustomerIds.isEmpty()) {
                return new Page<>(page, size);
            }
            wrapper.in(Customer::getId, dueCustomerIds);
        }

        Page<Customer> result = customerMapper.selectPage(new Page<>(page, size), wrapper);
        enrichFollowUps(result.getRecords());
        return result;
    }

    public Customer get(Long id) {
        return requireB2b(id);
    }

    public List<DuplicateCandidate> duplicates(String email, String companyName, String country,
                                                String externalSource, String externalId, Long excludeId) {
        String normalizedEmail = B2bNormalizer.email(email);
        String normalizedCompany = B2bNormalizer.company(companyName);
        String source = trimToNull(externalSource);
        String extId = trimToNull(externalId);
        if (normalizedEmail == null && normalizedCompany == null && (source == null || extId == null)) {
            return List.of();
        }

        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<Customer>()
                .eq(Customer::getBusinessType, B2bConstants.BUSINESS_TYPE_B2B)
                .isNull(Customer::getMergedIntoId)
                .ne(excludeId != null, Customer::getId, excludeId)
                .and(q -> {
                    boolean first = true;
                    if (source != null && extId != null) {
                        q.eq(Customer::getExternalSource, source).eq(Customer::getExternalId, extId);
                        first = false;
                    }
                    if (normalizedEmail != null) {
                        if (!first) q.or();
                        q.eq(Customer::getNormalizedEmail, normalizedEmail);
                        first = false;
                    }
                    if (normalizedCompany != null) {
                        if (!first) q.or();
                        q.eq(Customer::getNormalizedCompany, normalizedCompany);
                    }
                })
                .last("LIMIT 20");

        List<Customer> candidates = customerMapper.selectList(wrapper);
        return candidates.stream().map(candidate -> {
            List<String> reasons = new ArrayList<>();
            boolean externalMatch = source != null && extId != null
                    && source.equals(candidate.getExternalSource()) && extId.equals(candidate.getExternalId());
            boolean emailMatch = normalizedEmail != null && normalizedEmail.equals(candidate.getNormalizedEmail());
            boolean companyMatch = normalizedCompany != null && normalizedCompany.equals(candidate.getNormalizedCompany());
            if (externalMatch) reasons.add("外部身份相同");
            if (emailMatch) reasons.add("邮箱归一化后相同");
            if (companyMatch) reasons.add("公司名归一化后相同");
            boolean differentCompany = emailMatch && normalizedCompany != null
                    && candidate.getNormalizedCompany() != null
                    && !normalizedCompany.equals(candidate.getNormalizedCompany());
            boolean differentCountry = country != null && !country.isBlank()
                    && candidate.getCountry() != null && !candidate.getCountry().isBlank()
                    && !country.equalsIgnoreCase(candidate.getCountry());
            String risk = externalMatch ? "HIGH：同源同 ID"
                    : differentCompany ? "HIGH：邮箱相同但公司不同，禁止自动合并"
                    : differentCountry ? "HIGH：同名但国家不同，禁止自动合并"
                    : "MEDIUM：人工确认后再合并";
            return new DuplicateCandidate(candidate, reasons, risk);
        }).toList();
    }

    @Transactional
    public Customer changeStage(Long id, StageChangeRequest request, String actor) {
        Customer customer = requireB2b(id);
        if (customer.getMergedIntoId() != null) {
            throw new BusinessException(409, "已合并客户不能再改阶段");
        }
        String target = safeStage(request.stage());
        String from = customer.getPipelineStage();
        String owner = trimToNull(request.ownerName());
        if (owner == null) owner = actor;
        LambdaUpdateWrapper<Customer> update = new LambdaUpdateWrapper<Customer>()
                .eq(Customer::getId, id)
                .set(Customer::getPipelineStage, target)
                .set(Customer::getOwnerName, owner)
                .set(Customer::getUpdatedAt, LocalDateTime.now());
        customerMapper.update(null, update);
        if (!Objects.equals(from, target)) {
            recordStage(customer, from, target, owner, request.note());
        }
        return customerMapper.selectById(id);
    }

    @Transactional
    public EmailEvent addEmailEvent(Long id, EmailEventRequest request) {
        Customer customer = requireB2b(id);
        if (customer.getMergedIntoId() != null) {
            throw new BusinessException(409, "已合并客户不能再记录邮件");
        }
        String direction = safeDirection(request.direction());
        String status = safeEventStatus(request.status());
        String source = trimToNull(request.externalSource());
        String messageId = trimToNull(request.externalMessageId());
        if (source != null && messageId != null) {
            EmailEvent existing = emailEventMapper.selectOne(new LambdaQueryWrapper<EmailEvent>()
                    .eq(EmailEvent::getExternalSource, source)
                    .eq(EmailEvent::getExternalMessageId, messageId)
                    .last("LIMIT 1"));
            if (existing != null) {
                return existing;
            }
        }
        EmailEvent event = new EmailEvent();
        event.setCustomerId(id);
        event.setExternalSource(source);
        event.setExternalMessageId(messageId);
        event.setThreadId(trimToNull(request.threadId()));
        event.setDirection(direction);
        event.setEmailStatus(status);
        event.setOccurredAt(request.occurredAt());
        emailEventMapper.insert(event);

        LambdaUpdateWrapper<Customer> update = new LambdaUpdateWrapper<Customer>()
                .eq(Customer::getId, id)
                .set(Customer::getUpdatedAt, LocalDateTime.now());
        // A late-arriving older event must not overwrite the latest known email state.
        if (customer.getLastContactAt() == null || !request.occurredAt().isBefore(customer.getLastContactAt())) {
            update.set(Customer::getEmailStatus, status)
                    .set(Customer::getLastContactAt, request.occurredAt());
        }
        customerMapper.update(null, update);
        return event;
    }

    public List<EmailEvent> emailEvents(Long id) {
        requireB2b(id);
        return emailEventMapper.selectList(new LambdaQueryWrapper<EmailEvent>()
                .eq(EmailEvent::getCustomerId, id)
                .orderByDesc(EmailEvent::getOccurredAt)
                .orderByDesc(EmailEvent::getId));
    }

    @Transactional
    public FollowRecord addFollowUp(Long id, FollowUpRequest request, String actor) {
        Customer customer = requireB2b(id);
        if (customer.getMergedIntoId() != null) {
            throw new BusinessException(409, "已合并客户不能再新增跟进");
        }
        FollowRecord record = new FollowRecord();
        record.setCustomerId(id);
        record.setFollowType(trimToNull(request.followType()));
        record.setContent(request.content());
        record.setResult(trimToNull(request.result()));
        record.setOperatorName(trimToNull(request.operatorName()) == null ? actor : trimToNull(request.operatorName()));
        record.setRemark(trimToNull(request.remark()));
        record.setNextFollowTime(request.nextFollowTime());
        followRecordMapper.insert(record);
        return record;
    }

    public List<FollowRecord> followUps(Long id) {
        requireB2b(id);
        return followRecordMapper.selectList(new LambdaQueryWrapper<FollowRecord>()
                .eq(FollowRecord::getCustomerId, id)
                .orderByDesc(FollowRecord::getCreatedAt)
                .orderByDesc(FollowRecord::getId));
    }

    public List<TimelineItem> timeline(Long id) {
        requireB2b(id);
        List<TimelineItem> items = new ArrayList<>();
        for (StageEvent event : stageEventMapper.selectList(new LambdaQueryWrapper<StageEvent>()
                .eq(StageEvent::getCustomerId, id))) {
            items.add(new TimelineItem("STAGE", event.getCreatedAt(),
                    "阶段：" + Objects.toString(event.getFromStage(), "NEW") + " → " + event.getToStage(),
                    event.getNote(), event.getOwnerName()));
        }
        for (EmailEvent event : emailEventMapper.selectList(new LambdaQueryWrapper<EmailEvent>()
                .eq(EmailEvent::getCustomerId, id))) {
            items.add(new TimelineItem("EMAIL", event.getOccurredAt(),
                    "邮件：" + event.getEmailStatus(), event.getDirection(), null));
        }
        for (FollowRecord record : followRecordMapper.selectList(new LambdaQueryWrapper<FollowRecord>()
                .eq(FollowRecord::getCustomerId, id))) {
            items.add(new TimelineItem("FOLLOW_UP", record.getCreatedAt(),
                    "跟进", record.getContent(), record.getOperatorName()));
        }
        items.sort(Comparator.comparing(TimelineItem::at, Comparator.nullsLast(Comparator.naturalOrder())).reversed());
        return items;
    }

    @Transactional
    public Customer merge(Long sourceId, Long targetId, String mergedBy, String note) {
        if (Objects.equals(sourceId, targetId)) {
            throw new BusinessException(400, "不能合并到自身");
        }
        Customer source = requireB2b(sourceId);
        Customer target = requireB2b(targetId);
        if (source.getMergedIntoId() != null) {
            throw new BusinessException(409, "源客户已合并");
        }
        if (target.getMergedIntoId() != null) {
            throw new BusinessException(409, "目标客户已合并");
        }

        emailEventMapper.update(null, new LambdaUpdateWrapper<EmailEvent>()
                .eq(EmailEvent::getCustomerId, sourceId).set(EmailEvent::getCustomerId, targetId));
        stageEventMapper.update(null, new LambdaUpdateWrapper<StageEvent>()
                .eq(StageEvent::getCustomerId, sourceId).set(StageEvent::getCustomerId, targetId));
        followRecordMapper.update(null, new LambdaUpdateWrapper<FollowRecord>()
                .eq(FollowRecord::getCustomerId, sourceId).set(FollowRecord::getCustomerId, targetId));

        customerMapper.update(null, new LambdaUpdateWrapper<Customer>()
                .eq(Customer::getId, sourceId)
                .set(Customer::getMergedIntoId, targetId)
                .set(Customer::getUpdatedAt, LocalDateTime.now()));

        if (source.getLastContactAt() != null
                && (target.getLastContactAt() == null || source.getLastContactAt().isAfter(target.getLastContactAt()))) {
            customerMapper.update(null, new LambdaUpdateWrapper<Customer>()
                    .eq(Customer::getId, targetId)
                    .set(Customer::getLastContactAt, source.getLastContactAt())
                    .set(Customer::getEmailStatus, source.getEmailStatus())
                    .set(Customer::getUpdatedAt, LocalDateTime.now()));
        }

        MergeAudit audit = new MergeAudit();
        audit.setSourceId(sourceId);
        audit.setTargetId(targetId);
        audit.setMergedBy(mergedBy);
        audit.setNote(note);
        mergeAuditMapper.insert(audit);
        return customerMapper.selectById(targetId);
    }

    private void enrichFollowUps(List<Customer> customers) {
        if (customers.isEmpty()) return;
        List<Long> ids = customers.stream().map(Customer::getId).toList();
        List<FollowRecord> records = followRecordMapper.selectList(new LambdaQueryWrapper<FollowRecord>()
                .in(FollowRecord::getCustomerId, ids)
                .isNotNull(FollowRecord::getNextFollowTime)
                .orderByAsc(FollowRecord::getNextFollowTime));
        for (Customer customer : customers) {
            List<FollowRecord> own = records.stream()
                    .filter(record -> customer.getId().equals(record.getCustomerId()))
                    .toList();
            customer.setOpenFollowUps((long) own.size());
            customer.setNextFollowAt(own.isEmpty() ? null : own.get(0).getNextFollowTime());
        }
    }

    private List<Long> dueCustomerIds(String dueStatus) {
        if (dueStatus == null || dueStatus.isBlank()) return null;
        String status = dueStatus.trim().toLowerCase();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime today = now.toLocalDate().atStartOfDay();
        LambdaQueryWrapper<FollowRecord> wrapper = new LambdaQueryWrapper<>();
        switch (status) {
            case "overdue" -> wrapper.lt(FollowRecord::getNextFollowTime, now);
            case "today" -> wrapper.ge(FollowRecord::getNextFollowTime, today)
                    .lt(FollowRecord::getNextFollowTime, today.plusDays(1));
            case "upcoming" -> wrapper.ge(FollowRecord::getNextFollowTime, today.plusDays(1));
            case "unscheduled" -> wrapper.isNull(FollowRecord::getNextFollowTime);
            default -> throw new BusinessException(400, "不支持的跟进时间筛选");
        }
        return followRecordMapper.selectList(wrapper).stream()
                .map(FollowRecord::getCustomerId).filter(Objects::nonNull).distinct().toList();
    }

    private void recordStage(Customer customer, String from, String to, String owner, String note) {
        StageEvent event = new StageEvent();
        event.setCustomerId(customer.getId());
        event.setFromStage(from);
        event.setToStage(to);
        event.setOwnerName(owner);
        event.setNote(note);
        stageEventMapper.insert(event);
    }

    private Customer requireB2b(Long id) {
        Customer customer = customerMapper.selectById(id);
        if (customer == null || !B2bConstants.BUSINESS_TYPE_B2B.equals(customer.getBusinessType())) {
            throw new BusinessException(404, "B2B 客户不存在");
        }
        return customer;
    }

    private void requireB2bCompany(Customer input) {
        if (input.getCustomerName() == null || input.getCustomerName().isBlank()) {
            throw new BusinessException(400, "公司名称不能为空");
        }
        if (input.getCountry() == null || input.getCountry().isBlank()) {
            throw new BusinessException(400, "B2B 客户必须填写国家");
        }
    }

    private void copyEditable(Customer source, Customer target) {
        target.setCustomerName(trimToNull(source.getCustomerName()));
        target.setContactName(trimToNull(source.getContactName()));
        target.setPhone(trimToNull(source.getPhone()));
        target.setWechat(trimToNull(source.getWechat()));
        target.setSource(trimToNull(source.getSource()));
        target.setLevel(trimToNull(source.getLevel()));
        target.setStatus(trimToNull(source.getStatus()));
        target.setRemark(trimToNull(source.getRemark()));
        target.setCountry(trimToNull(source.getCountry()));
        target.setEmail(trimToNull(source.getEmail()));
        target.setWebsite(trimToNull(source.getWebsite()));
        target.setPublicContactChannel(trimToNull(source.getPublicContactChannel()));
        target.setOwnerName(trimToNull(source.getOwnerName()));
    }

    private void refreshNormalized(Customer customer) {
        customer.setNormalizedEmail(B2bNormalizer.email(customer.getEmail()));
        customer.setNormalizedCompany(B2bNormalizer.company(customer.getCustomerName()));
    }

    private String safeStage(String value) {
        try {
            return B2bConstants.stage(value);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, exception.getMessage());
        }
    }

    private String safeEmailStatus(String value) {
        try {
            return B2bConstants.emailStatus(value);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, exception.getMessage());
        }
    }

    private String safeDirection(String value) {
        try {
            return B2bConstants.direction(value);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, exception.getMessage());
        }
    }

    private String safeEventStatus(String value) {
        try {
            return B2bConstants.eventStatus(value);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(400, exception.getMessage());
        }
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
