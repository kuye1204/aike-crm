package com.aike.crm;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan({"com.aike.crm.mapper", "com.aike.crm.b2b.mapper", "com.aike.crm.gmail.mapper"})
@SpringBootApplication
public class AikeCrmApplication {

    public static void main(String[] args) {
        SpringApplication.run(AikeCrmApplication.class, args);
    }
}
