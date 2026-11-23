package com.example.activityplatform.service.impl;

import com.example.activityplatform.enumeration.UserStatus;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.User;
import com.example.activityplatform.pojo.vo.AdminUserStatusVO;
import com.example.activityplatform.service.AdminUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class AdminUserServiceIntegrationTest {

    @Autowired
    private AdminUserService adminUserService;

    @Autowired
    private UserMapper userMapper;

    @Test
    void userCanBeBannedAndRestoredWithoutDeletingTheRecord() {
        User user = new User();
        user.setUsername("a09_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        user.setPasswordHash("integration-test-only");
        user.setNickname("A09 integration test");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        assertEquals(1, userMapper.insert(user));
        assertNotNull(user.getId());

        AdminUserStatusVO banned = adminUserService.updateUserStatus(user.getId(), UserStatus.BANNED);
        assertEquals(UserStatus.BANNED, banned.getStatus());
        assertEquals("BANNED", userMapper.selectById(user.getId()).getStatus());
        assertNotNull(userMapper.selectById(user.getId()));

        AdminUserStatusVO restored = adminUserService.updateUserStatus(user.getId(), UserStatus.ACTIVE);
        assertEquals(UserStatus.ACTIVE, restored.getStatus());
        assertEquals("ACTIVE", userMapper.selectById(user.getId()).getStatus());
        assertNotNull(userMapper.selectById(user.getId()));
    }
}