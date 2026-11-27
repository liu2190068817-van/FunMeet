package com.example.activityplatform.registration;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 活动报名与候补微服务启动类。
 */
@SpringBootApplication
@MapperScan("com.example.activityplatform.registration.mapper")
@EnableFeignClients(basePackages = "com.example.activityplatform.api.client")
public class ActivityRegistrationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ActivityRegistrationServiceApplication.class, args);
    }
}
