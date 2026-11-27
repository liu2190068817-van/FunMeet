package com.example.activityplatform.activity;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 活动与分类管理微服务启动类。
 */
@SpringBootApplication
@MapperScan("com.example.activityplatform.activity.mapper")
@EnableFeignClients(basePackages = "com.example.activityplatform.api.client")
public class ActivityActivityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ActivityActivityServiceApplication.class, args);
    }
}
