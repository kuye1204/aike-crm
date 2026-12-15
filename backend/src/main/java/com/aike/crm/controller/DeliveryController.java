package com.aike.crm.controller;
import com.aike.crm.common.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
@RestController @RequestMapping("/api/delivery") @RequiredArgsConstructor
public class DeliveryController {
 private final JdbcTemplate db;
 private static final List<String> STAGES=List.of("需求确认","报价待确认","制作中","待验收","已交付","售后中","已结项");
 private static final String BASE="SELECT p.id AS projectId,p.project_name AS projectName,p.project_type AS projectType,p.source,p.status AS projectStatus,p.nas_path AS nasPath,c.customer_name AS customerName,p.price,COALESCE(d.stage,CASE WHEN p.status='已完成' THEN '已交付' WHEN p.status='进行中' THEN '制作中' ELSE '需求确认' END) AS stage,d.due_date AS dueDate,d.agreed_price AS agreedPrice,COALESCE(d.confirmed,FALSE) AS confirmed,COALESCE(d.requirements,'') AS requirements,COALESCE(d.input_files,'') AS inputFiles,COALESCE(d.output_files,'') AS outputFiles,COALESCE(d.acceptance,'') AS acceptance,COALESCE(d.revision_count,0) AS revisionCount,COALESCE(d.aftercare,'') AS aftercare,COALESCE(d.version,0) AS version FROM project p LEFT JOIN customer c ON c.id=p.customer_id LEFT JOIN crm_delivery d ON d.project_id=p.id";
 public record Draft(@NotBlank String stage, LocalDate dueDate,
  @DecimalMin("0") @DecimalMax("99999999.99") @Digits(integer=8,fraction=2) BigDecimal agreedPrice,
  @NotNull Boolean confirmed,@Size(max=2000) String requirements,@Size(max=2000) String inputFiles,
  @Size(max=2000) String outputFiles,@Size(max=1000) String acceptance,
  @NotNull @Min(0) @Max(10000) Integer revisionCount,@Size(max=2000) String aftercare,
  @NotNull @Min(0) Integer version,@Size(max=1000) String note) {}
 private String text(String s){return s==null?"":s.trim();}
 @GetMapping public ApiResponse<?> list(){return ApiResponse.success(db.queryForList(BASE+" ORDER BY d.due_date IS NULL,d.due_date,p.id DESC"));}
 @GetMapping("/{id}") public ApiResponse<?> detail(@PathVariable Long id){
  var rows=db.queryForList(BASE+" WHERE p.id=?",id);if(rows.isEmpty())throw new BusinessException("项目不存在");
  var result=rows.get(0);result.put("events",db.queryForList("SELECT id,stage,note,created_at AS createdAt FROM crm_delivery_event WHERE project_id=? ORDER BY id DESC",id));return ApiResponse.success(result);
 }
 @PutMapping("/{id}") @Transactional public ApiResponse<?> save(@PathVariable Long id,@Valid @RequestBody Draft d){
  var project=db.queryForList("SELECT id,status,price FROM project WHERE id=? FOR UPDATE",id);if(project.isEmpty())throw new BusinessException("项目不存在");
  if(!STAGES.contains(d.stage()))throw new BusinessException("项目阶段无效");
  if(Set.of("暂停","已取消").contains(String.valueOf(project.get(0).get("status"))))throw new BusinessException("请先在项目管理中恢复项目，再更新交付进度");
  var old=db.queryForList("SELECT version FROM crm_delivery WHERE project_id=?",id);
  int current=old.isEmpty()?0:((Number)old.get(0).get("version")).intValue();if(current!=d.version())throw new BusinessException("记录已被更新，请刷新后重新保存");
  if(STAGES.indexOf(d.stage())>=2 && (!d.confirmed()||d.agreedPrice()==null||d.dueDate()==null||text(d.requirements()).isEmpty()))throw new BusinessException("开始制作前请填写需求、约定价格和交期，并确认客户已同意");
  if(Set.of("待验收","已交付","售后中","已结项").contains(d.stage())&&text(d.outputFiles()).isEmpty())throw new BusinessException("请记录本次交付文件的链接、路径或版本说明");
  if(Set.of("已交付","已结项").contains(d.stage())&&text(d.acceptance()).isEmpty())throw new BusinessException("请记录客户验收结果");
  if(d.stage().equals("售后中")&&text(d.aftercare()).isEmpty())throw new BusinessException("请记录售后问题和处理安排");
  db.update("INSERT INTO crm_delivery (project_id,stage,due_date,agreed_price,confirmed,requirements,input_files,output_files,acceptance,revision_count,aftercare,version) VALUES (?,?,?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE stage=VALUES(stage),due_date=VALUES(due_date),agreed_price=VALUES(agreed_price),confirmed=VALUES(confirmed),requirements=VALUES(requirements),input_files=VALUES(input_files),output_files=VALUES(output_files),acceptance=VALUES(acceptance),revision_count=VALUES(revision_count),aftercare=VALUES(aftercare),version=VALUES(version)",id,d.stage(),d.dueDate(),d.agreedPrice(),d.confirmed(),text(d.requirements()),text(d.inputFiles()),text(d.outputFiles()),text(d.acceptance()),d.revisionCount(),text(d.aftercare()),current+1);
  String status=STAGES.indexOf(d.stage())<2?"待报价":Set.of("已交付","已结项").contains(d.stage())?"已完成":"进行中";
  if(d.agreedPrice()!=null)db.update("UPDATE project SET status=?,price=? WHERE id=?",status,d.agreedPrice(),id);else db.update("UPDATE project SET status=? WHERE id=?",status,id);
  String snapshot="价格："+d.agreedPrice()+"；交期："+d.dueDate()+"；客户已确认："+d.confirmed()+"；修改轮次："+d.revisionCount()+"\n需求："+text(d.requirements())+"\n来稿："+text(d.inputFiles())+"\n交付："+text(d.outputFiles())+"\n验收："+text(d.acceptance())+"\n售后："+text(d.aftercare())+"\n备注："+text(d.note());
  db.update("INSERT INTO crm_delivery_event (project_id,stage,note) VALUES (?,?,?)",id,d.stage(),snapshot);
  return detail(id);
 }
}
