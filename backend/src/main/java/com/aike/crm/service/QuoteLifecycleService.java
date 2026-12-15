package com.aike.crm.service;

import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Quotation;
import com.aike.crm.mapper.QuotationMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class QuoteLifecycleService {
    private final JdbcTemplate db;
    private final QuotationMapper quotations;
    private final ObjectMapper json;

    private void lock(Long id) {
        if (db.queryForList("SELECT id FROM quotation WHERE id=? FOR UPDATE", id).isEmpty())
            throw new BusinessException(404, "报价不存在");
    }

    @Transactional
    public void beforeEdit(Long id) {
        lock(id);
        if (confirmed(id)) throw new BusinessException(409, "客户已确认的报价不能修改，请新建报价处理变更");
        if (latest(id) == 0) snapshot(id);
    }

    private int latest(Long id) {
        return db.queryForObject("SELECT COALESCE(MAX(version),0) FROM crm_quote_revision WHERE quotation_id=?", Integer.class, id);
    }

    private boolean confirmed(Long id) {
        return db.queryForObject("SELECT COUNT(*) FROM crm_quote_confirmation WHERE quotation_id=?", Long.class, id) > 0;
    }

    @Transactional
    public void snapshot(Long id) {
        lock(id);
        var quote = quotations.selectById(id);
        var items = db.queryForList("SELECT id,product_id AS productId,sku,product_name AS productName,specification,unit,quantity,unit_price AS unitPrice,line_amount AS lineAmount FROM crm_quote_item WHERE quotation_id=? ORDER BY id",id);
        items.addAll(db.queryForList("SELECT id,NULL AS productId,'' AS sku,product_name AS productName,specification,unit,quantity,unit_price AS unitPrice,line_amount AS lineAmount FROM crm_service_quote_item WHERE quotation_id=? ORDER BY id",id));
        try {
            String value = json.writeValueAsString(Map.of("quotation",quote,"items",items));
            db.update("INSERT INTO crm_quote_revision (quotation_id,version,snapshot) VALUES (?,?,?)", id, latest(id)+1, value);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Cannot preserve quotation history", e);
        }
    }

    @Transactional
    public Map<String,Object> history(Long id) {
        lock(id);
        // Existing quotations are preserved on first access; earlier edits cannot be reconstructed.
        if (latest(id)==0) snapshot(id);
        var revisions=db.queryForList("SELECT version,snapshot,created_at AS createdAt FROM crm_quote_revision WHERE quotation_id=? ORDER BY version DESC",id);
        for(var revision:revisions) {
            try { revision.put("snapshot",json.readTree((String)revision.get("snapshot"))); }
            catch(com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
        }
        var confirmations=db.queryForList("SELECT version,reference_note AS referenceNote,confirmed_at AS confirmedAt FROM crm_quote_confirmation WHERE quotation_id=?",id);
        var result=new LinkedHashMap<String,Object>();
        result.put("revisions",revisions);
        result.put("confirmation",confirmations.isEmpty()?null:confirmations.get(0));
        return result;
    }

    @Transactional
    public void confirm(Long id,int version,String reference) {
        lock(id);
        if(confirmed(id)) throw new BusinessException(409,"报价已经确认，请刷新查看");
        if(latest(id)!=version || version<1) throw new BusinessException(409,"报价已有更新，请刷新并核对最新版本");
        Quotation q=quotations.selectById(id);
        if(q.getFinalAmount()==null || q.getFinalAmount().signum()<0) throw new BusinessException(400,"报价金额无效");
        db.update("INSERT INTO crm_quote_confirmation (quotation_id,version,reference_note) VALUES (?,?,?)",id,version,reference.trim());
        db.update("UPDATE quotation SET status='已接受',updated_at=CURRENT_TIMESTAMP WHERE id=?",id);
    }

    @Transactional
    public Map<String,Object> plan(Long id) {
        lock(id);
        var q=quotations.selectById(id);
        var result=new LinkedHashMap<String,Object>();
        result.put("confirmed",confirmed(id));
        result.put("total",q.getFinalAmount());
        // Only actual receipt statuses count. A refunded/voided receipt no longer counts as received.
        var paid=db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM payment WHERE quotation_id=? AND customer_id=? AND project_id=? AND status IN ('已收款','部分收款')",BigDecimal.class,id,q.getCustomerId(),q.getProjectId());
        result.put("paid",paid);
        result.put("outstanding",q.getFinalAmount().subtract(paid).max(BigDecimal.ZERO));
        result.put("overpayment",paid.subtract(q.getFinalAmount()).max(BigDecimal.ZERO));
        var plans=db.queryForList("SELECT deposit_amount AS depositAmount,deposit_due AS depositDue,balance_due AS balanceDue,version FROM crm_quote_payment_plan WHERE quotation_id=?",id);
        if(plans.isEmpty()) {result.put("plan",null);return result;}
        var p=plans.get(0);
        result.put("plan",p);
        result.put("stages",allocate(q.getFinalAmount(),(BigDecimal)p.get("depositAmount"),paid,
                LocalDate.parse(p.get("depositDue").toString()),LocalDate.parse(p.get("balanceDue").toString()),LocalDate.now()));
        return result;
    }

    @Transactional
    public void savePlan(Long id,BigDecimal deposit,LocalDate depositDue,LocalDate balanceDue,int expectedVersion) {
        lock(id);
        if(!confirmed(id)) throw new BusinessException(409,"请先记录客户确认的报价版本");
        var q=quotations.selectById(id);
        if(deposit.compareTo(q.getFinalAmount())>0) throw new BusinessException(400,"定金不能超过报价总额");
        if(balanceDue.isBefore(depositDue)) throw new BusinessException(400,"尾款到期日不能早于定金到期日");
        var versions=db.queryForList("SELECT version FROM crm_quote_payment_plan WHERE quotation_id=?",id);
        int current=versions.isEmpty()?0:((Number)versions.get(0).get("version")).intValue();
        if(current!=expectedVersion) throw new BusinessException(409,"收款计划已更新，请刷新后重试");
        if(current==0) db.update("INSERT INTO crm_quote_payment_plan (quotation_id,deposit_amount,deposit_due,balance_due,version) VALUES (?,?,?,?,1)",id,deposit,depositDue,balanceDue);
        else db.update("UPDATE crm_quote_payment_plan SET deposit_amount=?,deposit_due=?,balance_due=?,version=version+1,updated_at=CURRENT_TIMESTAMP WHERE quotation_id=?",deposit,depositDue,balanceDue,id);
    }

    public static List<Map<String,Object>> allocate(BigDecimal total,BigDecimal deposit,BigDecimal paid,LocalDate depositDue,LocalDate balanceDue,LocalDate today) {
        var receipt=paid.max(BigDecimal.ZERO);
        var depositPaid=receipt.min(deposit);
        var balance=total.subtract(deposit);
        var balancePaid=receipt.subtract(depositPaid).min(balance);
        return List.of(stage("定金",deposit,depositPaid,depositDue,today),stage("尾款",balance,balancePaid,balanceDue,today));
    }

    private static Map<String,Object> stage(String name,BigDecimal amount,BigDecimal paid,LocalDate due,LocalDate today) {
        var remaining=amount.subtract(paid);
        return Map.of("name",name,"amount",amount,"paid",paid,"outstanding",remaining,"dueDate",due,
                "status",remaining.signum()==0?"已收齐":due.isBefore(today)?"已逾期":"待收款");
    }
}
