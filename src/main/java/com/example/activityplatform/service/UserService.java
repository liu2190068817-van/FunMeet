package com.example.activityplatform.service;

import com.example.activityplatform.pojo.dto.UpdateUserProfileDTO;
import com.example.activityplatform.pojo.vo.UserProfileVO;

public interface UserService {

    /**
     * 根据当前认证用户 ID 查询本人资料，不返回密码或密码哈希。
     *
     * @param userId 当前登录用户 ID
     * @return 当前用户可公开查看的资料
     */
    UserProfileVO getMyProfile(Long userId);

    /**
     * 更新当前登录用户明确提供的昵称和头像资料，不允许修改角色或账号状态。
     *
     * @param userId 当前登录用户 ID
     * @param request 要更新的资料字段
     * @return 更新后的个人资料
     */
    UserProfileVO updateMyProfile(Long userId, UpdateUserProfileDTO request);
}