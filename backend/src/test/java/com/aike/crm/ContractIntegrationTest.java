package com.aike.crm;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
@SpringBootTest(properties="crm.contract-directory=${java.io.tmpdir}/aike-contract-tests") @AutoConfigureMockMvc @Transactional
@EnabledIfSystemProperty(named="crm.contract.integration",matches="true")
class ContractIntegrationTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
 long fixture(){String name="__contract_test_"+UUID.randomUUID();db.update("INSERT INTO customer(customer_name) VALUES (?)",name);long c=db.queryForObject("SELECT id FROM customer WHERE customer_name=?",Long.class,name);db.update("INSERT INTO project(customer_id,project_name) VALUES (?,?)",c,name);return db.queryForObject("SELECT id FROM project WHERE project_name=?",Long.class,name);}
 JsonNode upload(long p,String name,byte[] bytes)throws Exception{return json.readTree(mvc.perform(multipart("/api/projects/"+p+"/contracts").file(new MockMultipartFile("file",name,"application/octet-stream",bytes)).param("note","签署合同")).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));}
 JsonNode getJson(String url)throws Exception{return json.readTree(mvc.perform(get(url)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));}
 @Test void uploadListDownloadAndProjectIsolation()throws Exception{
  long p=fixture();byte[] content="%PDF-1.4\ncontract-test".getBytes();var result=upload(p,"设计合同.pdf",content);assertEquals(200,result.path("code").asInt(),result.toString());String id=result.path("data").path("id").asText();
  var rows=getJson("/api/projects/"+p+"/contracts").path("data");assertEquals(1,rows.size());assertEquals("设计合同.pdf",rows.get(0).path("name").asText());assertEquals("签署合同",rows.get(0).path("note").asText());
  assertEquals(0,getJson("/api/projects/"+fixture()+"/contracts").path("data").size());
  var download=mvc.perform(get("/api/contracts/"+id+"/download")).andReturn().getResponse();assertArrayEquals(content,download.getContentAsByteArray());assertEquals("nosniff",download.getHeader("X-Content-Type-Options"));assertTrue(download.getHeader("Content-Disposition").startsWith("attachment;"));
  assertEquals(200,upload(p,"设计合同.pdf",content).path("code").asInt());assertEquals(2,getJson("/api/projects/"+p+"/contracts").path("data").size());
 }
 @Test void rejectsInvalidFilesAndProjects()throws Exception{
  long p=fixture();assertEquals(400,upload(p,"x.exe",new byte[]{1}).path("code").asInt());assertEquals(400,upload(p,"x.pdf",new byte[0]).path("code").asInt());assertEquals(400,upload(p,"x.pdf",new byte[20*1024*1024+1]).path("code").asInt());assertEquals(404,upload(0,"x.pdf",new byte[]{1}).path("code").asInt());assertEquals(0,getJson("/api/projects/"+p+"/contracts").path("data").size());
 }
 @Test void protectsProjectWithContract()throws Exception{
  long p=fixture();upload(p,"x.pdf",new byte[]{1});var response=json.readTree(mvc.perform(delete("/api/projects/"+p)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));assertEquals(409,response.path("code").asInt());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM project WHERE id=?",Integer.class,p));
 }
 @Test void stripsPathsAndReportsMissingFiles()throws Exception{
  var result=upload(fixture(),"../../合同.pdf",new byte[]{1});assertEquals("合同.pdf",result.path("data").path("name").asText());String id=result.path("data").path("id").asText();
  Files.delete(Path.of(System.getProperty("java.io.tmpdir"),"aike-contract-tests",id));assertEquals(404,getJson("/api/contracts/"+id+"/download").path("code").asInt());assertEquals(404,getJson("/api/contracts/unknown/download").path("code").asInt());
 }
}
