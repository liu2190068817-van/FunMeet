package com.example.activityplatform.config;

import com.example.activityplatform.pojo.entity.User;
import com.example.activityplatform.mapper.UserMapper;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;

@Configuration
@Profile("local")
public class LocalAdminConfig {
    @Bean
    ApplicationRunner bootstrapLocalAdmin(Environment environment,
                                          UserMapper userMapper,
                                          PasswordEncoder passwordEncoder) {
        return args -> {
            String username = environment.getProperty("APP_BOOTSTRAP_ADMIN_USERNAME");
            String password = environment.getProperty("APP_BOOTSTRAP_ADMIN_PASSWORD");
            if (username == null && password == null) {
                return;
            }
            if (username == null || username.isBlank() || username.length() > 32
                    || password == null || password.length() < 12
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalArgumentException("Set a valid local bootstrap admin username and password (12-72 UTF-8 bytes)");
            }

            User existing = userMapper.selectByUsername(username);
            if (existing != null) {
                if (!"ADMIN".equals(existing.getRoleCode())) {
                    throw new IllegalStateException("Bootstrap username is already used by a non-admin account");
                }
                return;
            }

            User admin = new User();
            admin.setUsername(username);
            admin.setNickname(username);
            admin.setPasswordHash(passwordEncoder.encode(password));
            admin.setRoleCode("ADMIN");
            admin.setStatus("ACTIVE");
            userMapper.insert(admin);
        };
    }
}
