package com.example.activityplatform.notification;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 消息通知与定时提醒微服务启动类。
 */
@SpringBootApplication
@MapperScan("com.example.activityplatform.notification.mapper")
@EnableFeignClients(basePackages = "com.example.activityplatform.api.client")
@EnableScheduling
public class ActivityNotificationServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ActivityNotificationServiceApplication.class, args);
    }
}
