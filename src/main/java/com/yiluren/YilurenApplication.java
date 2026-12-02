package com.yiluren;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.yiluren.mapper")
public class YilurenApplication {
    public static void main(String[] args) {
        SpringApplication.run(YilurenApplication.class, args);
        System.out.println("\n  引路人 · 校园失物招领智能匹配平台");
        System.out.println("  http://127.0.0.1:8080\n");
    }
}
