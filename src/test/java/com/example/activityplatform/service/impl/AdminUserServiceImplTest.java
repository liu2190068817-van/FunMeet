package com.example.activityplatform.service.impl;

import com.example.activityplatform.enumeration.UserStatus;
import com.example.activityplatform.exception.InvalidUserStatusRequestException;
import com.example.activityplatform.exception.UserNotFoundException;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.User;
import com.example.activityplatform.pojo.vo.AdminUserListVO;
import com.example.activityplatform.pojo.vo.AdminUserStatusVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private AdminUserServiceImpl adminUserService;

    @Test
    void listAdminUsersReturnsUserSummariesFromMapper() {
        AdminUserListVO user = new AdminUserListVO();
        user.setId(8L);
        user.setUsername("sample-user");
        user.setNickname("Sample");
        user.setRoleCode("USER");
        user.setStatus("ACTIVE");
        List<AdminUserListVO> users = List.of(user);
        when(userMapper.selectAdminUserList()).thenReturn(users);

        List<AdminUserListVO> result = adminUserService.listAdminUsers();

        assertEquals(users, result);
        verify(userMapper).selectAdminUserList();
    }

    @Test
    void listAdminUsersReturnsEmptyListWhenNoUsersExist() {
        when(userMapper.selectAdminUserList()).thenReturn(List.of());

        List<AdminUserListVO> result = adminUserService.listAdminUsers();

        assertEquals(List.of(), result);
        verify(userMapper).selectAdminUserList();
    }

    @Test
    void updateUserStatusBansActiveUserWithoutDeletingRecord() {
        User user = new User();
        user.setId(8L);
        user.setStatus("ACTIVE");
        when(userMapper.selectById(8L)).thenReturn(user);
        when(userMapper.updateUserStatus(8L, "ACTIVE", "BANNED")).thenReturn(1);

        AdminUserStatusVO result = adminUserService.updateUserStatus(8L, UserStatus.BANNED);

        assertEquals(8L, result.getId());
        assertEquals(UserStatus.BANNED, result.getStatus());
        verify(userMapper).updateUserStatus(8L, "ACTIVE", "BANNED");
    }

    @Test
    void updateUserStatusRestoresBannedUser() {
        User user = new User();
        user.setId(8L);
        user.setStatus("BANNED");
        when(userMapper.selectById(8L)).thenReturn(user);
        when(userMapper.updateUserStatus(8L, "BANNED", "ACTIVE")).thenReturn(1);

        AdminUserStatusVO result = adminUserService.updateUserStatus(8L, UserStatus.ACTIVE);

        assertEquals(8L, result.getId());
        assertEquals(UserStatus.ACTIVE, result.getStatus());
        verify(userMapper).updateUserStatus(8L, "BANNED", "ACTIVE");
    }

    @Test
    void updateUserStatusTreatsRepeatedTargetAsSuccess() {
        User user = new User();
        user.setId(8L);
        user.setStatus("BANNED");
        when(userMapper.selectById(8L)).thenReturn(user);

        AdminUserStatusVO result = adminUserService.updateUserStatus(8L, UserStatus.BANNED);

        assertEquals(UserStatus.BANNED, result.getStatus());
        verify(userMapper, never()).updateUserStatus(8L, "BANNED", "BANNED");
    }

    @Test
    void updateUserStatusRejectsUnknownUser() {
        when(userMapper.selectById(404L)).thenReturn(null);

        assertThrows(UserNotFoundException.class,
                () -> adminUserService.updateUserStatus(404L, UserStatus.BANNED));

        verify(userMapper, never()).updateUserStatus(anyLong(), anyString(), anyString());
    }

    @Test
    void updateUserStatusRejectsMissingTargetStatus() {
        assertThrows(InvalidUserStatusRequestException.class,
                () -> adminUserService.updateUserStatus(8L, null));

        verify(userMapper, never()).selectById(anyLong());
    }
}