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
@EnabledIfSystemProperty(named="crm.integration", matches="true")
class DeliveryIntegrationTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
 JsonNode send(String method,String url,Object data) throws Exception {
  var req=method.equals("POST")?post(url):put(url);
  return json.readTree(mvc.perform(req.contentType("application/json").content(json.writeValueAsString(data))).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
 }
 @Test void serviceQuoteAndDeliveryLifecycle() throws Exception {
  String label="__service_test_"+UUID.randomUUID();
  db.update("INSERT INTO customer(customer_name) VALUES (?)",label);
  long customer=db.queryForObject("SELECT id FROM customer WHERE customer_name=?",Long.class,label);
  db.update("INSERT INTO project(customer_id,project_name,status) VALUES (?,?,'待报价')",customer,label);
  long project=db.queryForObject("SELECT id FROM project WHERE project_name=?",Long.class,label);
  var line=Map.of("productName","逆向抄数","specification","STEP，包含两次修改","unit","项","quantity",1,"unitPrice",800);
  var quote=Map.of("customerId",customer,"projectId",project,"title",label,"taxRate",0,"status","草稿","items",List.of(line));
  var result=send("POST","/api/manufacturing/quotations",quote);assertEquals(200,result.path("code").asInt(),result.toString());
  assertEquals(800,result.path("data").path("finalAmount").asInt());
  long quoteId=result.path("data").path("id").asLong();
  assertEquals("逆向抄数",db.queryForObject("SELECT product_name FROM crm_service_quote_item WHERE quotation_id=?",String.class,quoteId));
  var draft=new HashMap<String,Object>(Map.of("stage","制作中","confirmed",false,"revisionCount",0,"version",0,"requirements","逆向建模，交付STEP"));
  String url="/api/delivery/"+project;
  assertNotEquals(200,send("PUT",url,draft).path("code").asInt());
  draft.put("confirmed",true);draft.put("agreedPrice",800);draft.put("dueDate","2026-10-01");
  result=send("PUT",url,draft);assertEquals(200,result.path("code").asInt(),result.toString());assertEquals(1,result.path("data").path("version").asInt());
  assertNotEquals(200,send("PUT",url,draft).path("code").asInt());
  draft.put("version",1);draft.put("stage","已交付");assertNotEquals(200,send("PUT",url,draft).path("code").asInt());
  draft.put("outputFiles","壳体_V1.step，已发客户");draft.put("acceptance","客户确认通过");
  result=send("PUT",url,draft);assertEquals(200,result.path("code").asInt());assertEquals(2,result.path("data").path("events").size());
  draft.put("version",2);draft.put("stage","售后中");assertNotEquals(200,send("PUT",url,draft).path("code").asInt());
  draft.put("aftercare","增加安装孔，次日回复");draft.put("revisionCount",1);
  assertEquals(200,send("PUT",url,draft).path("code").asInt());
  assertEquals("进行中",db.queryForObject("SELECT status FROM project WHERE id=?",String.class,project));
  assertEquals(800,db.queryForObject("SELECT price FROM project WHERE id=?",java.math.BigDecimal.class,project).intValue());
 }
}
