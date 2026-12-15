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
class BulkIntegrationTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
 JsonNode send(String kind,String action,List<?> rows) throws Exception {
  return json.readTree(mvc.perform(post("/api/bulk/"+kind+"/"+action).contentType("application/json").content(json.writeValueAsString(Map.of("rows",rows)))).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
 }
 @Test void customerThenProjectAndRepeatProtection() throws Exception {
  String name="__bulk_"+UUID.randomUUID();
  var customer=List.of(Map.of("customerName",name,"phone","0013800012345","source","淘宝"));
  var preview=send("customers","preview",customer);assertEquals(1,preview.path("data").path("validCount").asInt(),preview.toString());
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM customer WHERE customer_name=?",Integer.class,name));
  assertEquals(200,send("customers","commit",customer).path("code").asInt());
  assertEquals("0013800012345",db.queryForObject("SELECT phone FROM customer WHERE customer_name=?",String.class,name));
  assertEquals("跟进中",db.queryForObject("SELECT status FROM customer WHERE customer_name=?",String.class,name));
  assertNotEquals(200,send("customers","commit",customer).path("code").asInt());
  var project=List.of(Map.of("customerName",name,"projectName","外壳逆向","projectType","逆向抄数","price","800.25"));
  var result=send("projects","commit",project);assertEquals(200,result.path("code").asInt(),result.toString());
  assertNotEquals(200,send("projects","commit",project).path("code").asInt());
  long id=db.queryForObject("SELECT id FROM customer WHERE customer_name=?",Long.class,name);
  assertEquals("逆向",db.queryForObject("SELECT project_type FROM project WHERE customer_id=?",String.class,id));
  assertEquals("800.25",db.queryForObject("SELECT price FROM project WHERE customer_id=?",java.math.BigDecimal.class,id).toPlainString());
 }
 @Test void invalidRowsPreventEntireBatchAndKeepRowNumbers() throws Exception {
  String name="__bulk_"+UUID.randomUUID();
  var rows=List.of(Map.of("customerName",name),Map.of("customerName","","_row","12","phone","0".repeat(21)));
  var result=send("customers","preview",rows);assertEquals(1,result.path("data").path("errorCount").asInt());assertEquals(12,result.path("data").path("rows").get(1).path("rowNumber").asInt());
  assertNotEquals(200,send("customers","commit",rows).path("code").asInt());
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM customer WHERE customer_name=?",Integer.class,name));
  assertEquals(1,send("customers","preview",List.of(Map.of("customerName",name),Map.of("customerName",name))).path("data").path("errorCount").asInt());
  assertNotEquals(200,send("customers","preview",Collections.nCopies(501,Map.of("customerName",name))).path("code").asInt());
 }
 @Test void ambiguousCustomersAndInvalidAmountsAreRejected() throws Exception {
  String name="__bulk_"+UUID.randomUUID();
  db.update("INSERT INTO customer(customer_name) VALUES (?),(?)",name,name);
  var rows=List.of(Map.of("customerName",name,"projectName","样件","price","-1"),Map.of("customerName",name+"missing","projectName","结构","paidAmount","1.001"));
  var result=send("projects","preview",rows);assertEquals(2,result.path("data").path("errorCount").asInt());
  assertTrue(result.path("data").path("rows").get(0).path("errors").toString().contains("重名"));
  assertTrue(result.path("data").path("rows").get(1).path("errors").toString().contains("未找到"));
  assertNotEquals(200,send("projects","commit",rows).path("code").asInt());
 }
}
