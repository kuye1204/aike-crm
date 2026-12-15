package com.aike.crm.controller;

import com.aike.crm.common.ApiResponse;
import com.aike.crm.common.BusinessException;
import com.aike.crm.entity.Quotation;
import com.aike.crm.mapper.CustomerMapper;
import com.aike.crm.mapper.ProjectMapper;
import com.aike.crm.service.QuotationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/manufacturing")
@RequiredArgsConstructor
public class ManufacturingController {
 private final JdbcTemplate db;
 private final CustomerMapper customers;
 private final ProjectMapper projects;
 private final QuotationService quotations;
 private final com.aike.crm.service.QuoteLifecycleService lifecycle;
 private static final String PRODUCT = "SELECT id, sku, name, specification, unit, reference_price AS referencePrice, moq, lead_days AS leadDays, active, document_url AS documentUrl, remark FROM crm_product";
 private static final String SAMPLE = "SELECT s.id, s.sample_no AS sampleNo, s.customer_id AS customerId, s.project_id AS projectId, s.product_id AS productId, s.quotation_id AS quotationId, s.quantity, s.status, s.due_date AS dueDate, s.sent_date AS sentDate, s.courier, s.tracking_no AS trackingNo, s.requirement, s.feedback, c.customer_name AS customerName, p.project_name AS projectName, g.name AS productName FROM crm_sample s LEFT JOIN customer c ON c.id=s.customer_id LEFT JOIN project p ON p.id=s.project_id LEFT JOIN crm_product g ON g.id=s.product_id";
 public record ProductDraft(@NotBlank @Size(max=80) String sku, @NotBlank @Size(max=160) String name,
  @Size(max=1000) String specification, @NotBlank @Size(max=20) String unit,
  @NotNull @DecimalMin("0") @DecimalMax("99999999.99") @Digits(integer=8,fraction=2) BigDecimal referencePrice,
  @NotNull @Min(1) @Max(1000000) Integer moq, @NotNull @Min(0) @Max(3650) Integer leadDays,
  @NotNull Boolean active, @Size(max=1000) String documentUrl, @Size(max=1000) String remark) {}
 public record QuoteLine(Long productId, @Size(max=160) String productName, @Size(max=1000) String specification, @Size(max=20) String unit, @NotNull @DecimalMin("0.001") @DecimalMax("999999") @Digits(integer=6,fraction=3) BigDecimal quantity,
  @NotNull @DecimalMin("0") @DecimalMax("99999999.99") @Digits(integer=8,fraction=2) BigDecimal unitPrice) {}
 public record QuoteDraft(@NotNull Long customerId, @NotNull Long projectId, @NotBlank @Size(max=200) String title,
  @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3,fraction=2) BigDecimal taxRate,
  @NotBlank String status, @Size(max=500) String remark, @NotEmpty @Size(max=100) List<@Valid QuoteLine> items) {}
 public record SampleDraft(@NotNull Long customerId, @NotNull Long projectId, @NotNull Long productId, Long quotationId,
  @NotNull @Min(1) @Max(1000000) Integer quantity, @NotBlank String status, LocalDate dueDate, LocalDate sentDate,
  @Size(max=100) String courier, @Size(max=100) String trackingNo, @Size(max=1000) String requirement, @Size(max=1000) String feedback) {}
 private String text(String value) { return value == null ? "" : value.trim(); }
 private void relationship(Long customerId, Long projectId) {
  var project = projects.selectById(projectId);
  if (customers.selectById(customerId)==null || project==null || !customerId.equals(project.getCustomerId()))
   throw new BusinessException("请选择属于该客户的项目");
 }
 private Map<String,Object> product(Long id) {
  var rows=db.queryForList(PRODUCT+" WHERE id=?",id);
  if(rows.isEmpty()) throw new BusinessException("产品不存在");
  return rows.get(0);
 }
 private boolean enabled(Object value) { return Boolean.TRUE.equals(value) || "1".equals(String.valueOf(value)); }
 @GetMapping("/products") public ApiResponse<?> products(@RequestParam(defaultValue="") String keyword) {
  String query="%"+keyword.trim()+"%";
  return ApiResponse.success(db.queryForList(PRODUCT+" WHERE sku LIKE ? OR name LIKE ? ORDER BY id DESC", query, query));
 }
 @PostMapping("/products") @Transactional public ApiResponse<?> createProduct(@Valid @RequestBody ProductDraft draft) { return saveProduct(null,draft); }
 @PutMapping("/products/{id}") @Transactional public ApiResponse<?> updateProduct(@PathVariable Long id,@Valid @RequestBody ProductDraft draft) { product(id); return saveProduct(id,draft); }
 private ApiResponse<?> saveProduct(Long id, ProductDraft d) {
  if(!text(d.documentUrl()).isEmpty() && !text(d.documentUrl()).matches("https?://[^\\s]+")) throw new BusinessException("资料链接请填写 http 或 https 地址");
  var values = new ArrayList<Object>(Arrays.asList(text(d.sku()),text(d.name()),text(d.specification()),text(d.unit()),d.referencePrice(),d.moq(),d.leadDays(),d.active(),text(d.documentUrl()),text(d.remark())));
  try {
   if(id==null) db.update("INSERT INTO crm_product (sku,name,specification,unit,reference_price,moq,lead_days,active,document_url,remark) VALUES (?,?,?,?,?,?,?,?,?,?)",values.toArray());
   else { values.add(id); db.update("UPDATE crm_product SET sku=?,name=?,specification=?,unit=?,reference_price=?,moq=?,lead_days=?,active=?,document_url=?,remark=? WHERE id=?",values.toArray()); }
  } catch(DuplicateKeyException ex) { throw new BusinessException("产品编码已存在，请使用不同编码"); }
  return ApiResponse.success(db.queryForMap(PRODUCT+" WHERE sku=?",text(d.sku())));
 }
 @GetMapping("/quotations/{id}/items") public ApiResponse<?> items(@PathVariable Long id) {
  if(quotations.getById(id)==null) throw new BusinessException("报价不存在");
  var result=db.queryForList("SELECT id, product_id AS productId, sku, product_name AS productName, specification, unit, quantity, unit_price AS unitPrice, line_amount AS lineAmount FROM crm_quote_item WHERE quotation_id=? ORDER BY id",id);
  result.addAll(db.queryForList("SELECT id, NULL AS productId, '' AS sku, product_name AS productName, specification, unit, quantity, unit_price AS unitPrice, line_amount AS lineAmount FROM crm_service_quote_item WHERE quotation_id=? ORDER BY id",id));
  return ApiResponse.success(result);
 }
 @PostMapping("/quotations") @Transactional public ApiResponse<?> createQuote(@Valid @RequestBody QuoteDraft d) { return saveQuote(null,d); }
 @PutMapping("/quotations/{id}") @Transactional public ApiResponse<?> updateQuote(@PathVariable Long id,@Valid @RequestBody QuoteDraft d) { return saveQuote(id,d); }
 private ApiResponse<?> saveQuote(Long id, QuoteDraft d) {
  relationship(d.customerId(),d.projectId());
  if(!Set.of("草稿","已发送","已接受","已拒绝").contains(d.status())) throw new BusinessException("报价状态无效");
  if(id!=null) lifecycle.beforeEdit(id);
  Quotation q = id==null ? new Quotation() : quotations.getById(id);
  if(q==null) throw new BusinessException("报价不存在");
  if(id!=null && (!q.getCustomerId().equals(d.customerId()) || !q.getProjectId().equals(d.projectId()))) throw new BusinessException("已有报价不能更换所属客户和项目");
  if(id!=null && db.queryForObject("SELECT COUNT(*) FROM payment WHERE quotation_id=?",Long.class,id)>0) throw new BusinessException("该报价已有收款记录，请新建报价保留历史");
  if(id!=null && db.queryForObject("SELECT COUNT(*) FROM crm_sample WHERE quotation_id=?",Long.class,id)>0) throw new BusinessException("该报价已关联打样，请新建报价保留历史");
  var snapshots = new ArrayList<Map<String,Object>>();
  BigDecimal subtotal=BigDecimal.ZERO;
  for(var line:d.items()) {
   Map<String,Object> p;
   if(line.productId()==null) {
    if(text(line.productName()).isEmpty()) throw new BusinessException("请填写设计服务名称");
    p=new HashMap<>(); p.put("name",text(line.productName())); p.put("specification",text(line.specification())); p.put("unit",text(line.unit()).isEmpty()?"项":text(line.unit())); p.put("sku","");p.put("active",true);p.put("moq",0);
   } else p=product(line.productId());
   if(!enabled(p.get("active"))) throw new BusinessException("停用产品不能加入新报价");
   if(line.quantity().compareTo(new BigDecimal(p.get("moq").toString()))<0) throw new BusinessException("报价数量不能小于产品起订量："+p.get("name"));
   subtotal=subtotal.add(line.quantity().multiply(line.unitPrice()).setScale(2,RoundingMode.HALF_UP)); snapshots.add(p);
  }
  BigDecimal total=calculateTotal(subtotal,d.taxRate());
  if(total.compareTo(new BigDecimal("99999999.99"))>0) throw new BusinessException("报价总额超出上限");
  q.setCustomerId(d.customerId()); q.setProjectId(d.projectId()); q.setTitle(text(d.title()));
  q.setAmount(subtotal); q.setTaxRate(d.taxRate()); q.setTaxIncluded(d.taxRate().signum()>0); q.setFinalAmount(total); q.setStatus(d.status()); q.setRemark(text(d.remark()));
  q.setUpdatedAt(java.time.LocalDateTime.now());
  if(id==null) { q.setQuotationNo("BJ"+LocalDate.now().toString().replace("-","")+UUID.randomUUID().toString().replace("-","").substring(0,12)); quotations.save(q); }
  else quotations.updateById(q);
  db.update("DELETE FROM crm_quote_item WHERE quotation_id=?",q.getId());
  db.update("DELETE FROM crm_service_quote_item WHERE quotation_id=?",q.getId());
  for(int i=0;i<d.items().size();i++) { var l=d.items().get(i); var p=snapshots.get(i);
   if(l.productId()==null) db.update("INSERT INTO crm_service_quote_item (quotation_id,product_name,specification,unit,quantity,unit_price,line_amount) VALUES (?,?,?,?,?,?,?)",q.getId(),p.get("name"),p.get("specification"),p.get("unit"),l.quantity(),l.unitPrice(),l.quantity().multiply(l.unitPrice()).setScale(2,RoundingMode.HALF_UP));
   else db.update("INSERT INTO crm_quote_item (quotation_id,product_id,sku,product_name,specification,unit,quantity,unit_price,line_amount) VALUES (?,?,?,?,?,?,?,?,?)",q.getId(),l.productId(),p.get("sku"),p.get("name"),p.get("specification"),p.get("unit"),l.quantity(),l.unitPrice(),l.quantity().multiply(l.unitPrice()).setScale(2,RoundingMode.HALF_UP));
  }
  lifecycle.snapshot(q.getId());
  return ApiResponse.success(q);
 }
 public static BigDecimal calculateTotal(BigDecimal subtotal, BigDecimal rate) { return subtotal.add(subtotal.multiply(rate).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP)).setScale(2,RoundingMode.HALF_UP); }
 @GetMapping("/samples") public ApiResponse<?> samples(@RequestParam(defaultValue="") String status) {
  return ApiResponse.success(status.isBlank()?db.queryForList(SAMPLE+" ORDER BY s.id DESC"):db.queryForList(SAMPLE+" WHERE s.status=? ORDER BY s.id DESC",status));
 }
 @PostMapping("/samples") @Transactional public ApiResponse<?> createSample(@Valid @RequestBody SampleDraft d) { return saveSample(null,d); }
 @PutMapping("/samples/{id}") @Transactional public ApiResponse<?> updateSample(@PathVariable Long id,@Valid @RequestBody SampleDraft d) { return saveSample(id,d); }
 private ApiResponse<?> saveSample(Long id,SampleDraft d) {
  relationship(d.customerId(),d.projectId()); product(d.productId());
  if(!Set.of("待打样","打样中","已寄样","已确认","需修改").contains(d.status())) throw new BusinessException("打样状态无效");
  if(Set.of("已寄样","已确认").contains(d.status()) && (d.sentDate()==null || text(d.courier()).isEmpty() || text(d.trackingNo()).isEmpty())) throw new BusinessException("寄样后请填写寄出日期、快递公司和单号");
  if(Set.of("已确认","需修改").contains(d.status()) && text(d.feedback()).isEmpty()) throw new BusinessException("请填写客户反馈");
  if(d.sentDate()!=null && d.sentDate().isAfter(LocalDate.now())) throw new BusinessException("实际寄出日期不能晚于今天");
  if(d.quotationId()!=null) { var q=quotations.getById(d.quotationId());
   if(q==null || !d.customerId().equals(q.getCustomerId()) || !d.projectId().equals(q.getProjectId())) throw new BusinessException("报价必须属于当前客户和项目");
   if(db.queryForObject("SELECT COUNT(*) FROM crm_quote_item WHERE quotation_id=? AND product_id=?",Long.class,d.quotationId(),d.productId())==0) throw new BusinessException("所选产品不在该报价明细中");
  }
  if(id!=null && db.queryForObject("SELECT COUNT(*) FROM crm_sample WHERE id=?",Long.class,id)==0) throw new BusinessException("打样单不存在");
  var args=new ArrayList<Object>(Arrays.asList(d.customerId(),d.projectId(),d.productId(),d.quotationId(),d.quantity(),d.status(),d.dueDate(),d.sentDate(),text(d.courier()),text(d.trackingNo()),text(d.requirement()),text(d.feedback())));
  if(id==null) { String number="SY"+UUID.randomUUID().toString().replace("-","").substring(0,16); args.add(number);
   db.update("INSERT INTO crm_sample (customer_id,project_id,product_id,quotation_id,quantity,status,due_date,sent_date,courier,tracking_no,requirement,feedback,sample_no) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",args.toArray());
   return ApiResponse.success(db.queryForMap(SAMPLE+" WHERE s.sample_no=?",number));
  }
  args.add(id); db.update("UPDATE crm_sample SET customer_id=?,project_id=?,product_id=?,quotation_id=?,quantity=?,status=?,due_date=?,sent_date=?,courier=?,tracking_no=?,requirement=?,feedback=? WHERE id=?",args.toArray());
  return ApiResponse.success(db.queryForMap(SAMPLE+" WHERE s.id=?",id));
 }
}
