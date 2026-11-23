package com.example.activityplatform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.mybatis.spring.annotation.MapperScan;

@MapperScan("com.example.activityplatform.mapper")
@SpringBootApplication
public class ActivityPlatformApplication {

	public static void main(String[] args) {
		SpringApplication.run(ActivityPlatformApplication.class, args);
	}

}
