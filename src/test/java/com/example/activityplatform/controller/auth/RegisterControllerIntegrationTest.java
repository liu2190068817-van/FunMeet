package com.example.activityplatform.controller.auth;

import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Transactional
class RegisterControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void publicRegistrationCreatesActiveUserAndAllowsSubsequentLogin() throws Exception {
        String username = uniqueUsername();

        mockMvc.perform(registerRequest(username, "123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.username").value(username))
                .andExpect(jsonPath("$.data.roleCode").value("USER"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());

        User user = userMapper.selectByUsername(username);
        assertNotNull(user);
        assertEquals(username, user.getNickname());
        assertEquals("USER", user.getRoleCode());
        assertEquals("ACTIVE", user.getStatus());
        assertNotEquals("123", user.getPasswordHash());
        assertTrue(passwordEncoder.matches("123", user.getPasswordHash()));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.roleCode").value("USER"));
    }

    @Test
    void registrationTrimsUsernameAndCannotChoosePrivilegedRoleOrStatus() throws Exception {
        String username = uniqueUsername();
        String requestBody = "{\"username\":\"  " + username + "  \",\"password\":\"123\","
                + "\"roleCode\":\"ADMIN\",\"status\":\"BANNED\"}";

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value(username))
                .andExpect(jsonPath("$.data.roleCode").value("USER"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        User user = userMapper.selectByUsername(username);
        assertNotNull(user);
        assertEquals("USER", user.getRoleCode());
        assertEquals("ACTIVE", user.getStatus());
    }

    @Test
    void duplicateUsernameReturnsConflictEvenWhenCaseDiffers() throws Exception {
        String username = uniqueUsername();
        mockMvc.perform(registerRequest(username, "123"))
                .andExpect(status().isOk());

        mockMvc.perform(registerRequest(username.toUpperCase(Locale.ROOT), "123"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.msg").value("USERNAME_ALREADY_EXISTS"));
    }

    @Test
    void blankOrOverlongBcryptPasswordIsRejected() throws Exception {
        mockMvc.perform(registerRequest("valid_user", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_REGISTER_REQUEST"));

        mockMvc.perform(registerRequest("valid_user", "x".repeat(73)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_REGISTER_REQUEST"));
        mockMvc.perform(registerRequest("valid_user", "你".repeat(25)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_REGISTER_REQUEST"));
    }

    @Test
    void acceptsPasswordAtTheBcryptByteLimit() throws Exception {
        String username = uniqueUsername();
        String password = "p".repeat(72);

        mockMvc.perform(registerRequest(username, password))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleCode").value("USER"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    void registrationRejectsBlankOrOverlongUsername() throws Exception {
        mockMvc.perform(registerRequest("   ", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_REGISTER_REQUEST"));

        mockMvc.perform(registerRequest("u".repeat(33), "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value("INVALID_REGISTER_REQUEST"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder registerRequest(
            String username, String password) {
        return post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    private String uniqueUsername() {
        return "u01_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }
}
