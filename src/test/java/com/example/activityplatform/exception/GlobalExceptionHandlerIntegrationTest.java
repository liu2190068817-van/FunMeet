package com.example.activityplatform.exception;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.activityplatform.common.utils.JwtUtil;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class GlobalExceptionHandlerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserMapper userMapper;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void preservesCategoryAndActivityValidationErrorCodes() throws Exception {
        String adminToken = activeAdminToken();

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_CATEGORY_REQUEST"));

        mockMvc.perform(post("/api/v1/admin/activities/1/reject")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_REJECTION"));
    }

    @Test
    void preservesActivityParameterErrorCodes() throws Exception {
        String adminToken = activeAdminToken();

        mockMvc.perform(get("/api/v1/admin/activities")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_STATUS"));

        mockMvc.perform(post("/api/v1/admin/activities/not-a-number/approve")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_ACTIVITY_ID"));
    }

    @Test
    void preservesActivityNotFoundErrorCode() throws Exception {
        mockMvc.perform(post("/api/v1/admin/activities/9223372036854775807/approve")
                        .header("Authorization", "Bearer " + activeAdminToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.msg").value("ACTIVITY_NOT_FOUND"));
    }

    private String activeAdminToken() {
        User admin = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getRoleCode, "ADMIN")
                .eq(User::getStatus, "ACTIVE")
                .last("LIMIT 1"));
        assertNotNull(admin, "Integration tests need an active admin account in the local database");
        return JwtUtil.createJWT(jwtSecret, 3_600_000L,
                Map.of("sub", admin.getId().toString(), "role", "ADMIN"));
    }
}