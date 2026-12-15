package com.aike.crm;
import com.aike.crm.service.BackupService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.jdbc.core.JdbcTemplate;
import javax.sql.DataSource;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.sql.*;
import java.net.URI;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(properties="crm.backup-auto=false")
@EnabledIfSystemProperty(named="crm.backup.integration",matches="true")
class BackupIntegrationTest {
 static Path root;static{try{root=Files.createTempDirectory("crm-backup-verification-");}catch(Exception e){throw new RuntimeException(e);}}
 @DynamicPropertySource static void props(DynamicPropertyRegistry r){r.add("crm.backup-directory",()->root.resolve("backups").toString());r.add("crm.contract-directory",()->root.resolve("contracts").toString());}
 @Autowired BackupService service;@Autowired ObjectMapper json;@Autowired DataSource source;@Autowired JdbcTemplate db;
 @Value("${spring.datasource.username}") String username;@Value("${spring.datasource.password}") String password;
 @Test void backupCanRestoreIntoSeparateDatabase()throws Exception{
  Files.createDirectories(root.resolve("contracts"));String fileId=UUID.randomUUID().toString();byte[] content="backup-original-contract".getBytes();Files.write(root.resolve("contracts").resolve(fileId),content);
  // Include any pre-existing originals needed by the live read-only snapshot.
  Path contractSource=Path.of(System.getenv().getOrDefault("CRM_CONTRACT_DIR","data/contracts"));for(String id:db.queryForList("SELECT id FROM crm_contract",String.class)){Path sourceFile=contractSource.resolve(id);if(Files.exists(sourceFile))Files.copy(sourceFile,root.resolve("contracts").resolve(id));}
  service.create();assertFalse((Boolean)service.status().get("running"));Path archive=root.resolve("backups").resolve(service.status().get("latest").toString());BackupService.verify(archive,json);
  Path sql=root.resolve("restore.sql");try(var zip=new ZipFile(archive.toFile())){assertArrayEquals(content,zip.getInputStream(zip.getEntry("contracts/"+fileId)).readAllBytes());Files.copy(zip.getInputStream(zip.getEntry("database.sql")),sql);}
  String name="crm_restore_test_"+UUID.randomUUID().toString().replace("-","");URI uri;try(var c=source.getConnection()){uri=URI.create(c.getMetaData().getURL().substring(5));}
  db.execute("CREATE DATABASE `"+name+"` CHARACTER SET utf8mb4");
  try{
   var pb=new ProcessBuilder(System.getenv().getOrDefault("MYSQL_CLI_PATH","mysql"),"--host="+uri.getHost(),"--port="+(uri.getPort()<0?3306:uri.getPort()),"--user="+username,"--default-character-set=utf8mb4","--database="+name);
   pb.environment().put("MYSQL_PWD",password);pb.redirectInput(sql.toFile());pb.redirectOutput(root.resolve("restore.log").toFile());pb.redirectError(root.resolve("restore-error.log").toFile());var process=pb.start();assertTrue(process.waitFor(90,TimeUnit.SECONDS));assertEquals(0,process.exitValue());
   for(String table:List.of("customer","project","quotation","payment","follow_record","crm_contract","crm_quote_revision")){assertEquals(db.queryForObject("SELECT COUNT(*) FROM `"+table+"`",Long.class),db.queryForObject("SELECT COUNT(*) FROM `"+name+"`.`"+table+"`",Long.class));}
  }finally{db.execute("DROP DATABASE `"+name+"`");}
 }
 @AfterAll static void cleanup()throws Exception{try(var paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
}
