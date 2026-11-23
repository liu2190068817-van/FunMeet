package com.example.activityplatform;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class ActivityPlatformApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
    }

    @Test
    void adminEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/admin/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void rejectingActivityRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/admin/activities/1/reject")
                        .contentType("application/json")
                        .content("{\"reason\":\"测试拒绝原因\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void adminUserListRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void adminUserStatusUpdateRequiresAuthentication() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/users/1/status")
                        .contentType("application/json")
                        .content("{\"status\":\"BANNED\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void cancelingActivityRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/admin/activities/1/cancel"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void approvingActivityRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/admin/activities/1/approve"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void adminCategoryCreationRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/v1/admin/categories")
                        .contentType("application/json")
                        .content("{\"name\":\"测试分类\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }

    @Test
    void loginRejectsBlankCredentials() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("INVALID_LOGIN_REQUEST"));
    }

    @Test
    void adminCategoryStatusUpdateRequiresAuthentication() throws Exception {
        mockMvc.perform(patch("/api/v1/admin/categories/7/status")
                        .contentType("application/json")
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("UNAUTHORIZED"));
    }
}