package com.aike.crm.service;

import com.aike.crm.common.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import javax.sql.DataSource;
import java.nio.file.*;
import java.io.*;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;
import java.security.*;

@Service @EnableScheduling
public class BackupService {
 private final DataSource source; private final JdbcTemplate db; private final ObjectMapper json;
 public BackupService(DataSource source,JdbcTemplate db,ObjectMapper json){this.source=source;this.db=db;this.json=json;}
 @Value("${crm.backup-directory:${user.dir}/data/backups}") String directory;
 @Value("${crm.contract-directory:${user.dir}/data/contracts}") String contracts;
    @Value("${crm.mysqldump:mysqldump}") String executable;
 @Value("${spring.datasource.username}") String username;
 @Value("${spring.datasource.password}") String password;
 @Value("${crm.backup-auto:true}") boolean automatic;
 private final AtomicBoolean running=new AtomicBoolean();
 private volatile String error="";
 public Map<String,Object> status()throws IOException {
  var result=new LinkedHashMap<String,Object>();result.put("running",running.get());result.put("automatic",automatic);result.put("error",error);
  result.put("directory",Path.of(directory).toAbsolutePath().normalize().toString());
  var files=archives();result.put("count",files.size());
  result.put("latest",files.isEmpty()?null:files.getFirst().getFileName().toString());return result;
 }
 private List<Path> archives()throws IOException {
  Path root=Path.of(directory);if(!Files.exists(root))return List.of();
  try(var stream=Files.list(root)){return stream.filter(p->p.getFileName().toString().matches("crm-backup-[0-9T-]+-[a-f0-9-]+\\.zip")).sorted(Comparator.reverseOrder()).toList();}
 }
 @Scheduled(initialDelay=60000,fixedDelay=3600000)
 public void scheduled(){
  if(!automatic || running.get())return;
  try{String prefix="crm-backup-"+LocalDate.now();if(archives().stream().noneMatch(p->p.getFileName().toString().startsWith(prefix)))create();}
  catch(Exception e){error="自动备份失败，请检查备份目录空间与数据库工具后重试";org.slf4j.LoggerFactory.getLogger(getClass()).error("CRM automatic backup failed: {}",e.getClass().getSimpleName());}
 }
 public Map<String,Object> create()throws Exception {
  if(!running.compareAndSet(false,true))throw new BusinessException(409,"备份正在进行，请稍后查看");
  Path work=null;error="";
  try{
   Path root=Path.of(directory).toAbsolutePath().normalize();Files.createDirectories(root);work=Files.createTempDirectory(root,".building-");
   URI uri;try(var connection=source.getConnection()){uri=URI.create(connection.getMetaData().getURL().substring(5));}
   String database=uri.getPath().substring(1);if(!database.matches("[A-Za-z0-9_]+"))throw new IOException("Unsupported database name");
   Path sql=work.resolve("database.sql"), log=work.resolve("dump-error.log");
   var pb=new ProcessBuilder(executable,"--host="+uri.getHost(),"--port="+(uri.getPort()<0?3306:uri.getPort()),"--user="+username,"--single-transaction","--quick","--hex-blob","--no-tablespaces","--set-gtid-purged=OFF","--default-character-set=utf8mb4","--result-file="+sql,database);
   pb.environment().put("MYSQL_PWD",password);pb.redirectError(log.toFile());pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
   var process=pb.start();if(!process.waitFor(180,TimeUnit.SECONDS)){process.destroyForcibly();process.waitFor(10,TimeUnit.SECONDS);throw new IOException("Database dump timed out");}
   if(process.exitValue()!=0 || !Files.isRegularFile(sql) || Files.size(sql)==0)throw new IOException("Database dump failed");
   // Files are immutable and written before metadata commits. Copy after the database snapshot.
   var required=db.queryForList("SELECT id FROM crm_contract",String.class);
   for(String id:required)if(!Files.isRegularFile(Path.of(contracts,id)))throw new IOException("Missing contract original");
   String name="crm-backup-"+LocalDateTime.now().withNano(0).toString().replace(':','-')+"-"+UUID.randomUUID()+".zip";
   Path zip=work.resolve("archive.zip");var hashes=new LinkedHashMap<String,String>();
   try(var out=new ZipOutputStream(Files.newOutputStream(zip))){
    add(out,sql,"database.sql",hashes);
    Path files=Path.of(contracts);if(Files.exists(files))try(var stream=Files.list(files)){
     for(Path f:stream.filter(Files::isRegularFile).toList())if(f.getFileName().toString().matches("[a-f0-9-]{36}"))add(out,f,"contracts/"+f.getFileName(),hashes);
    }
    out.putNextEntry(new ZipEntry("manifest.json"));out.write(json.writeValueAsBytes(Map.of("createdAt",LocalDateTime.now().toString(),"database",database,"sha256",hashes,"format",1)));out.closeEntry();
   }
   verify(zip,json);
   Files.move(zip,root.resolve(name),StandardCopyOption.ATOMIC_MOVE);
   return status();
  }catch(Exception e){error="备份未完成，请检查磁盘空间、合同原件和数据库工具";throw new BusinessException(500,error);}
  finally{
   if(work!=null)try(var entries=Files.list(work)){for(Path f:entries.toList())Files.deleteIfExists(f);}catch(IOException ignored){}
   if(work!=null)try{Files.deleteIfExists(work);}catch(IOException ignored){}
   running.set(false);
  }
 }
 private static void add(ZipOutputStream out,Path path,String name,Map<String,String> hashes)throws Exception {
  var digest=MessageDigest.getInstance("SHA-256");out.putNextEntry(new ZipEntry(name));try(var in=new DigestInputStream(Files.newInputStream(path),digest)){in.transferTo(out);}out.closeEntry();hashes.put(name,HexFormat.of().formatHex(digest.digest()));
 }
 public static void verify(Path path,ObjectMapper json)throws Exception {
  try(var zip=new ZipFile(path.toFile())){var manifest=json.readTree(zip.getInputStream(zip.getEntry("manifest.json")));var fields=manifest.path("sha256").fields();while(fields.hasNext()){
   var field=fields.next();var entry=zip.getEntry(field.getKey());if(entry==null)throw new IOException("Missing backup entry");var digest=MessageDigest.getInstance("SHA-256");try(var in=new DigestInputStream(zip.getInputStream(entry),digest)){in.transferTo(OutputStream.nullOutputStream());}if(!HexFormat.of().formatHex(digest.digest()).equals(field.getValue().asText()))throw new IOException("Backup checksum mismatch");
  }}
 }
}
