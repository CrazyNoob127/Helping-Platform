package com.helpinghand;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.helpinghand.mapper")
public class HelpinghandApplication {

    public static void main(String[] args) {
        SpringApplication.run(HelpinghandApplication.class, args);
    }
}
