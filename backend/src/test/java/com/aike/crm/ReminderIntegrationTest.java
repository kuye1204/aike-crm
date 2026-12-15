package com.aike.crm;
import com.aike.crm.controller.ReminderController;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
@SpringBootTest(properties="crm.backup-auto=false") @AutoConfigureMockMvc @Transactional
@EnabledIfSystemProperty(named="crm.backup.integration",matches="true")
class ReminderIntegrationTest {
 @Autowired MockMvc mvc;@Autowired JdbcTemplate db;@Autowired ObjectMapper json;
 @Test void excludesClosedFollowupsAndInactiveDeliveries()throws Exception {
  String name="__reminder_"+UUID.randomUUID();db.update("INSERT INTO customer(customer_name) VALUES (?)",name);long c=db.queryForObject("SELECT id FROM customer WHERE customer_name=?",Long.class,name);
  db.update("INSERT INTO project(customer_id,project_name,status) VALUES (?,?,'进行中')",c,name);long p=db.queryForObject("SELECT id FROM project WHERE project_name=?",Long.class,name);
  for(String status:List.of("有意向","已成交","无效"))db.update("INSERT INTO follow_record(customer_id,project_id,content,result,next_follow_time) VALUES (?,?,?,?,?)",c,p,name,status,LocalDateTime.now().minusDays(1));
  db.update("INSERT INTO crm_delivery(project_id,stage,due_date) VALUES (?,'制作中',?)",p,LocalDate.now().minusDays(1));
  var data=json.readTree(mvc.perform(get("/api/reminders")).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).path("data");
  int count=0;for(var f:data.path("follow"))if(f.path("customerId").asLong()==c)count++;assertEquals(1,count);assertTrue(data.path("delivery").toString().contains(name));
  db.update("UPDATE project SET status='暂停' WHERE id=?",p);data=json.readTree(mvc.perform(get("/api/reminders")).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).path("data");assertFalse(data.path("delivery").toString().contains(name));
 }
}
