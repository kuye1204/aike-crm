package com.aike.crm.controller;

import com.aike.crm.common.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import org.springframework.core.io.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.*;

@RestController @RequiredArgsConstructor
public class ContractController {
 private final JdbcTemplate db;
 @Value("${crm.contract-directory:${user.dir}/data/contracts}") private String directory;
 private void project(long id) {
  if(db.queryForObject("SELECT COUNT(*) FROM project WHERE id=?",Integer.class,id)==0)
   throw new BusinessException(404,"项目不存在");
 }
 private Path file(String id) {
  if(!id.matches("[a-f0-9-]{36}")) throw new BusinessException(404,"合同不存在");
  return Path.of(directory).toAbsolutePath().normalize().resolve(id);
 }
 @GetMapping("/api/projects/{projectId}/contracts")
 public ApiResponse<?> list(@PathVariable long projectId) {
  project(projectId);
  return ApiResponse.success(db.queryForList("SELECT id, original_name AS name, file_size AS size, note, created_at AS createdAt FROM crm_contract WHERE project_id=? ORDER BY created_at DESC,id",projectId));
 }
 @PostMapping("/api/projects/{projectId}/contracts") @Transactional
 public ApiResponse<?> upload(@PathVariable long projectId,@RequestParam MultipartFile file,@RequestParam(defaultValue="") String note)throws IOException {
  project(projectId);
  if(file.isEmpty() || file.getSize()>20L*1024*1024) throw new BusinessException(400,"请选择非空文件，单个文件不能超过20MB");
  String name=Objects.toString(file.getOriginalFilename(),"").replace('\\','/');
  name=name.substring(name.lastIndexOf('/')+1).replaceAll("[\\p{Cntrl}]", "").strip();
  if(name.isBlank() || name.length()>180) throw new BusinessException(400,"文件名不能为空，且不能超过180个字符");
  String extension=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
  if(!Set.of("pdf","doc","docx","jpg","jpeg","png").contains(extension)) throw new BusinessException(400,"仅支持PDF、Word、JPG和PNG文件");
  if(note.length()>500) throw new BusinessException(400,"备注不能超过500个字符");
  String id=UUID.randomUUID().toString();Path target=file(id);Files.createDirectories(target.getParent());
  // A rolled-back database insert must not leave a file behind.
  TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
   @Override public void afterCompletion(int status){if(status!=STATUS_COMMITTED)try{Files.deleteIfExists(target);}catch(IOException e){org.slf4j.LoggerFactory.getLogger(ContractController.class).error("Failed to clean rolled-back contract {}",id,e);}}
  });
  try(var input=file.getInputStream()){Files.copy(input,target);}
  db.update("INSERT INTO crm_contract(id,project_id,original_name,file_size,note) VALUES (?,?,?,?,?)",id,projectId,name,file.getSize(),note.strip());
  return ApiResponse.success(Map.of("id",id,"name",name));
 }
 @GetMapping("/api/contracts/{id}/download")
 public ResponseEntity<Resource> download(@PathVariable String id)throws IOException {
  Path target=file(id);
  var rows=db.queryForList("SELECT original_name FROM crm_contract WHERE id=?",id);
  if(rows.isEmpty())throw new BusinessException(404,"合同不存在");
  if(!Files.isRegularFile(target))throw new BusinessException(404,"合同原件未找到，请联系管理员检查文件备份");
  return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).contentLength(Files.size(target))
   .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename((String)rows.getFirst().get("original_name"),StandardCharsets.UTF_8).build().toString())
   .header("X-Content-Type-Options","nosniff").header(HttpHeaders.CACHE_CONTROL,"no-store")
   .body(new FileSystemResource(target));
 }
 @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
 public ResponseEntity<?> oversized(){return ResponseEntity.status(413).body(ApiResponse.error(400,"单个合同不能超过20MB"));}
}
