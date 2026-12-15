package com.aike.crm.controller;
import com.aike.crm.common.ApiResponse;
import com.aike.crm.service.BackupService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@RestController @RequiredArgsConstructor @RequestMapping("/api/backups")
public class BackupController {
 private final BackupService backups;
 @GetMapping public ApiResponse<?> status()throws Exception{return ApiResponse.success(backups.status());}
 @PostMapping public ApiResponse<?> create()throws Exception{return ApiResponse.success(backups.create());}
}
