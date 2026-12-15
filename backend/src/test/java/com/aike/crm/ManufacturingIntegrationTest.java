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
class ManufacturingIntegrationTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
 JsonNode postJson(String route,Object data) throws Exception { return json.readTree(mvc.perform(post(route).contentType("application/json").content(json.writeValueAsString(data))).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)); }
 JsonNode putJson(String route,Object data) throws Exception { return json.readTree(mvc.perform(put(route).contentType("application/json").content(json.writeValueAsString(data))).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)); }
 @Test void productQuoteSampleWorkflowAndValidation() throws Exception {
  String label="__crm_test_"+UUID.randomUUID();
  db.update("INSERT INTO customer(customer_name) VALUES (?)",label);
  Long customer=db.queryForObject("SELECT id FROM customer WHERE customer_name=?",Long.class,label);
  db.update("INSERT INTO project(customer_id,project_name) VALUES (?,?)",customer,label);
  Long project=db.queryForObject("SELECT id FROM project WHERE project_name=?",Long.class,label);
  var product=new HashMap<String,Object>(Map.of("sku",label,"name","测试产品","specification","原始规格","unit","件","referencePrice",12.35,"moq",2,"leadDays",7,"active",true));
  JsonNode response=postJson("/api/manufacturing/products",product); assertEquals(200,response.path("code").asInt(),response.toString());
  long productId=response.path("data").path("id").asLong();
  assertNotEquals(200,postJson("/api/manufacturing/products",product).path("code").asInt());
  var line=new HashMap<String,Object>(Map.of("productId",productId,"quantity",3,"unitPrice",12.35));
  var quote=new HashMap<String,Object>(Map.of("customerId",customer,"projectId",project,"title",label,"taxRate",13,"status","草稿","items",List.of(line)));
  response=postJson("/api/manufacturing/quotations",quote); assertEquals(200,response.path("code").asInt(),response.toString());
  long quoteId=response.path("data").path("id").asLong(); assertEquals("41.87",response.path("data").path("finalAmount").asText());
  quote.put("customerId",-1); assertNotEquals(200,postJson("/api/manufacturing/quotations",quote).path("code").asInt()); quote.put("customerId",customer);
  line.put("quantity",1); assertNotEquals(200,postJson("/api/manufacturing/quotations",quote).path("code").asInt());
  line.put("quantity",3);line.put("unitPrice",-1);assertNotEquals(200,postJson("/api/manufacturing/quotations",quote).path("code").asInt());line.put("unitPrice",12.35);
  product.put("specification","新规格");assertEquals(200,putJson("/api/manufacturing/products/"+productId,product).path("code").asInt());
  var detail=json.readTree(mvc.perform(get("/api/manufacturing/quotations/"+quoteId+"/items")).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
  assertEquals("原始规格",detail.path("data").get(0).path("specification").asText());
  var sample=new HashMap<String,Object>(Map.of("customerId",customer,"projectId",project,"productId",productId,"quotationId",quoteId,"quantity",1,"status","待打样"));
  response=postJson("/api/manufacturing/samples",sample);assertEquals(200,response.path("code").asInt(),response.toString());
  long sampleId=response.path("data").path("id").asLong();
  sample.put("status","已寄样");assertNotEquals(200,putJson("/api/manufacturing/samples/"+sampleId,sample).path("code").asInt());
  sample.put("sentDate",java.time.LocalDate.now().toString());sample.put("courier","测试快递");sample.put("trackingNo",label);
  assertEquals(200,putJson("/api/manufacturing/samples/"+sampleId,sample).path("code").asInt());
  sample.put("status","已确认");assertNotEquals(200,putJson("/api/manufacturing/samples/"+sampleId,sample).path("code").asInt());sample.put("feedback","尺寸符合要求");
  assertEquals(200,putJson("/api/manufacturing/samples/"+sampleId,sample).path("code").asInt());
  assertNotEquals(200,putJson("/api/manufacturing/quotations/"+quoteId,quote).path("code").asInt());
 }
}
