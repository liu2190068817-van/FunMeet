package com.example.activityplatform.service;

import com.example.activityplatform.enumeration.UserStatus;
import com.example.activityplatform.pojo.vo.AdminUserListVO;
import com.example.activityplatform.pojo.vo.AdminUserStatusVO;

import java.util.List;

public interface AdminUserService {

    /**
     * 查询管理端用户列表，不返回密码或密码哈希。
     *
     * @return 用户资料及账号状态列表
     */
    List<AdminUserListVO> listAdminUsers();

    /**
     * 停用或恢复用户账号；只修改状态，不删除用户及其业务记录。
     *
     * @param id 用户 ID
     * @param status 目标账号状态
     * @return 用户 ID 和更新后的账号状态
     */
    AdminUserStatusVO updateUserStatus(Long id, UserStatus status);
}