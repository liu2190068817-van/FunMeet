package com.example.activityplatform.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 用户与认证微服务启动类。
 */
@SpringBootApplication
@MapperScan("com.example.activityplatform.user.mapper")
public class ActivityUserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ActivityUserServiceApplication.class, args);
    }
}
