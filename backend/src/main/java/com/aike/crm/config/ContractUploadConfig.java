package com.aike.crm.config;
import jakarta.servlet.MultipartConfigElement;
import org.springframework.boot.web.servlet.MultipartConfigFactory;
import org.springframework.context.annotation.*;
import org.springframework.util.unit.DataSize;
@Configuration
public class ContractUploadConfig {
 @Bean public MultipartConfigElement multipartConfigElement() {
  var config=new MultipartConfigFactory();
  config.setMaxFileSize(DataSize.ofMegabytes(20));
  config.setMaxRequestSize(DataSize.ofMegabytes(21));
  return config.createMultipartConfig();
 }
}
