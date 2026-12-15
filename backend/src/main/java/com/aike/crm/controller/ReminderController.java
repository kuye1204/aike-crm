package com.aike.crm.controller;
import com.aike.crm.common.ApiResponse;
import com.aike.crm.service.QuoteLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
@RestController @RequiredArgsConstructor
public class ReminderController {
 private final JdbcTemplate db;
 @GetMapping("/api/reminders") public ApiResponse<?> list(){
  LocalDate today=LocalDate.now();
  var follow=db.queryForList("SELECT f.id,f.customer_id AS customerId,f.project_id AS projectId,c.customer_name AS name,f.next_follow_time AS dueDate,f.content FROM follow_record f LEFT JOIN customer c ON c.id=f.customer_id WHERE f.next_follow_time < ? AND COALESCE(f.result,'') NOT IN ('已成交','无效') ORDER BY f.next_follow_time",today.plusDays(1).atStartOfDay());
  var delivery=db.queryForList("SELECT p.id AS projectId,p.project_name AS name,d.due_date AS dueDate,d.stage FROM crm_delivery d JOIN project p ON p.id=d.project_id WHERE d.due_date<=? AND d.stage NOT IN ('已交付','已结项') AND COALESCE(p.status,'') NOT IN ('暂停','已取消') ORDER BY d.due_date",today.plusDays(7));
  var plans=db.queryForList("SELECT q.id,q.quotation_no AS name,q.final_amount AS total,p.deposit_amount AS deposit,p.deposit_due AS depositDue,p.balance_due AS balanceDue,COALESCE((SELECT SUM(r.amount) FROM payment r WHERE r.quotation_id=q.id AND r.customer_id=q.customer_id AND r.project_id=q.project_id AND r.status IN ('已收款','部分收款')),0) AS paid FROM crm_quote_payment_plan p JOIN quotation q ON q.id=p.quotation_id");
  var receipts=new ArrayList<Map<String,Object>>();
  for(var p:plans){for(var stage:QuoteLifecycleService.allocate((BigDecimal)p.get("total"),(BigDecimal)p.get("deposit"),(BigDecimal)p.get("paid"),LocalDate.parse(p.get("depositDue").toString()),LocalDate.parse(p.get("balanceDue").toString()),today)){
   if(((BigDecimal)stage.get("outstanding")).signum()>0 && !((LocalDate)stage.get("dueDate")).isAfter(today.plusDays(7))){
    var row=new LinkedHashMap<>(stage);row.put("quotationId",p.get("id"));row.put("quotationNo",p.get("name"));receipts.add(row);
   }
  }}
  receipts.sort(Comparator.comparing(p->p.get("dueDate").toString()));
  return ApiResponse.success(Map.of("follow",follow,"delivery",delivery,"receipts",receipts,"today",today.toString()));
 }
}

