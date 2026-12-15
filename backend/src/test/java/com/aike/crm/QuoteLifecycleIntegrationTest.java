package com.aike.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest @AutoConfigureMockMvc @Transactional
@EnabledIfSystemProperty(named="crm.quote.integration",matches="true")
class QuoteLifecycleIntegrationTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
 JsonNode send(String method,String url,Object data)throws Exception{
  var request=method.equals("POST")?post(url):put(url);
  return json.readTree(mvc.perform(request.contentType("application/json").content(json.writeValueAsString(data))).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
 }
 JsonNode read(String url)throws Exception{return json.readTree(mvc.perform(get(url)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));}
 long[] fixture(){
  String name="__quote_plan_test_"+UUID.randomUUID();
  db.update("INSERT INTO customer (customer_name) VALUES (?)",name);
  long c=db.queryForObject("SELECT id FROM customer WHERE customer_name=?",Long.class,name);
  db.update("INSERT INTO project (customer_id,project_name) VALUES (?,?)",c,name);
  return new long[]{c,db.queryForObject("SELECT id FROM project WHERE project_name=?",Long.class,name)};
 }
 Map<String,Object> draft(long[] f,int price){return Map.of("customerId",f[0],"projectId",f[1],"title","测试服务","status","草稿","taxRate",0,"items",List.of(Map.of("productName","逆向建模","quantity",1,"unitPrice",price)));}
 long create(long[] f)throws Exception{var res=send("POST","/api/manufacturing/quotations",draft(f,1000));assertEquals(200,res.path("code").asInt(),res.toString());return res.path("data").path("id").asLong();}

 @Test void versionsConfirmationPlanAndReceipts()throws Exception{
  var f=fixture();long id=create(f);
  assertEquals(200,send("PUT","/api/manufacturing/quotations/"+id,draft(f,1200)).path("code").asInt());
  var h=read("/api/quotations/"+id+"/versions").path("data");
  assertEquals(2,h.path("revisions").size());
  assertEquals(1000,h.path("revisions").get(1).path("snapshot").path("quotation").path("finalAmount").asInt());
  assertEquals(1000,h.path("revisions").get(1).path("snapshot").path("items").get(0).path("unitPrice").asInt());
  assertEquals(200,send("POST","/api/quotations/"+id+"/confirm-version",Map.of("version",2,"referenceNote","测试客户确认")).path("code").asInt());
  assertEquals(200,send("PUT","/api/quotations/"+id+"/payment-plan",Map.of("version",0,"depositAmount",300,"depositDue","2020-01-01","balanceDue","2099-01-01")).path("code").asInt());
  for(var status:List.of("已收款","部分收款","待确认","已退款","作废")){
   var result=send("POST","/api/payments",Map.of("customerId",f[0],"projectId",f[1],"quotationId",id,"paymentNo",UUID.randomUUID().toString(),"amount",200,"status",status));
   assertEquals(200,result.path("code").asInt(),result.toString());
  }
  var summary=read("/api/quotations/"+id+"/payment-plan").path("data");
  assertEquals(400,summary.path("paid").asInt());assertEquals(800,summary.path("outstanding").asInt());
  assertEquals(300,summary.path("stages").get(0).path("paid").asInt());assertEquals(100,summary.path("stages").get(1).path("paid").asInt());
  assertEquals("已收齐",summary.path("stages").get(0).path("status").asText());
 }
 @Test void rejectsStaleVersionAndUnconfirmedPlan()throws Exception{
  long id=create(fixture());
  assertEquals(409,send("POST","/api/quotations/"+id+"/confirm-version",Map.of("version",2,"referenceNote","确认")).path("code").asInt());
  assertEquals(409,send("PUT","/api/quotations/"+id+"/payment-plan",Map.of("version",0,"depositAmount",300,"depositDue","2020-01-01","balanceDue","2099-01-01")).path("code").asInt());
 }
 @Test void confirmedQuotationCannotBeEditedByEitherEndpoint()throws Exception{
  var f=fixture();long id=create(f);
  send("POST","/api/quotations/"+id+"/confirm-version",Map.of("version",1,"referenceNote","确认"));
  assertEquals(409,send("PUT","/api/manufacturing/quotations/"+id,draft(f,2000)).path("code").asInt());
  assertEquals(409,send("PUT","/api/quotations/"+id,Map.of("customerId",f[0],"projectId",f[1],"title","修改","finalAmount",2000)).path("code").asInt());
  assertEquals(1000,db.queryForObject("SELECT final_amount FROM quotation WHERE id=?",Integer.class,id));
 }
 @Test void validatesPlanBoundsAndConcurrency()throws Exception{
  long id=create(fixture());send("POST","/api/quotations/"+id+"/confirm-version",Map.of("version",1,"referenceNote","确认"));
  String url="/api/quotations/"+id+"/payment-plan";
  assertEquals(400,send("PUT",url,Map.of("version",0,"depositAmount",1001,"depositDue","2020-01-01","balanceDue","2099-01-01")).path("code").asInt());
  assertEquals(400,send("PUT",url,Map.of("version",0,"depositAmount",100,"depositDue","2099-01-01","balanceDue","2020-01-01")).path("code").asInt());
  assertEquals(200,send("PUT",url,Map.of("version",0,"depositAmount",100,"depositDue","2020-01-01","balanceDue","2099-01-01")).path("code").asInt());
  assertEquals(409,send("PUT",url,Map.of("version",0,"depositAmount",200,"depositDue","2020-01-01","balanceDue","2099-01-01")).path("code").asInt());
 }
 @Test void rejectsPaymentForOtherProject()throws Exception{
  var f=fixture();var other=fixture();long id=create(f);
  var result=send("POST","/api/payments",Map.of("customerId",other[0],"projectId",other[1],"quotationId",id,"paymentNo",UUID.randomUUID().toString(),"amount",100,"status","已收款"));
  assertEquals(400,result.path("code").asInt());
 }
}
