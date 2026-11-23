package com.example.activityplatform.service.impl;

import com.example.activityplatform.enumeration.UserStatus;
import com.example.activityplatform.exception.InvalidUserStatusRequestException;
import com.example.activityplatform.exception.UserNotFoundException;
import com.example.activityplatform.exception.UserStatusUpdateConflictException;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.entity.User;
import com.example.activityplatform.pojo.vo.AdminUserListVO;
import com.example.activityplatform.pojo.vo.AdminUserStatusVO;
import com.example.activityplatform.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private final UserMapper userMapper;

    /**
     * 查询管理端用户列表，不返回密码或密码哈希。
     *
     * @return 用户资料及账号状态列表
     */
    @Override
    @Transactional(readOnly = true)
    public List<AdminUserListVO> listAdminUsers() {
        return userMapper.selectAdminUserList();
    }

    /**
     * 停用或恢复用户账号；状态相同的重复请求视为成功，账号记录始终保留。
     *
     * @param id 用户 ID
     * @param status 目标账号状态
     * @return 用户 ID 和更新后的账号状态
     */
    @Override
    @Transactional
    public AdminUserStatusVO updateUserStatus(Long id, UserStatus status) {
        if (status == null) {
            throw new InvalidUserStatusRequestException();
        }

        User user = userMapper.selectById(id);
        if (user == null) {
            throw new UserNotFoundException();
        }

        String targetStatus = status.name();
        String currentStatus = user.getStatus();
        if (targetStatus.equals(currentStatus)) {
            return toUserStatusVO(id, status);
        }

        int updatedRows = userMapper.updateUserStatus(id, currentStatus, targetStatus);
        if (updatedRows > 0) {
            return toUserStatusVO(id, status);
        }

        User latestUser = userMapper.selectById(id);
        if (latestUser == null) {
            throw new UserNotFoundException();
        }
        if (targetStatus.equals(latestUser.getStatus())) {
            return toUserStatusVO(id, status);
        }
        throw new UserStatusUpdateConflictException();
    }

    private AdminUserStatusVO toUserStatusVO(Long id, UserStatus status) {
        AdminUserStatusVO response = new AdminUserStatusVO();
        response.setId(id);
        response.setStatus(status);
        return response;
    }
}