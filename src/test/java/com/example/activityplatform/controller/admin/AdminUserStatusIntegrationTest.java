package com.example.activityplatform.controller.admin;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.activityplatform.common.utils.JwtUtil;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class AdminUserStatusIntegrationTest {

    private static final String USER_PASSWORD = "A09Test@2026";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void adminCanBanAndRestoreUserAndBanTakesEffectForLoginAndExistingTokens() throws Exception {
        User targetUser = createUser("USER");
        String userToken = createToken(targetUser, "USER");
        String adminToken = createToken(findActiveAdmin(), "ADMIN");

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", targetUser.getId())
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.msg").value("FORBIDDEN"));

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", targetUser.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_USER_STATUS"));

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", Long.MAX_VALUE)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("USER_NOT_FOUND"));

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", targetUser.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.id").value(targetUser.getId()))
                .andExpect(jsonPath("$.data.status").value("BANNED"));

        org.junit.jupiter.api.Assertions.assertEquals("BANNED", userMapper.selectById(targetUser.getId()).getStatus());

        mockMvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + targetUser.getUsername() +
                                "\",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.msg").value("INVALID_CREDENTIALS"));

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", targetUser.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + targetUser.getUsername() +
                                "\",\"password\":\"" + USER_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"));

        org.junit.jupiter.api.Assertions.assertEquals("ACTIVE", userMapper.selectById(targetUser.getId()).getStatus());
    }

    private User createUser(String roleCode) {
        User user = new User();
        user.setUsername("a09_http_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        user.setPasswordHash(passwordEncoder.encode(USER_PASSWORD));
        user.setNickname("A09 HTTP test user");
        user.setRoleCode(roleCode);
        user.setStatus("ACTIVE");
        userMapper.insert(user);
        return user;
    }

    private User findActiveAdmin() {
        return userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getRoleCode, "ADMIN")
                .eq(User::getStatus, "ACTIVE")
                .last("LIMIT 1"));
    }

    private String createToken(User user, String role) {
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", user.getId().toString(), "role", role));
    }
}
