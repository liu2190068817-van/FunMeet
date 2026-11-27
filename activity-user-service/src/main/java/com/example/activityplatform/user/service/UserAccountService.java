package com.example.activityplatform.user.service;

import com.example.activityplatform.user.pojo.dto.AuthRequestDTO;
import com.example.activityplatform.user.pojo.dto.UpdateUserProfileDTO;
import com.example.activityplatform.user.pojo.dto.UpdateUserStatusDTO;
import com.example.activityplatform.user.pojo.vo.LoginVO;
import com.example.activityplatform.user.pojo.vo.UserProfileVO;
import java.util.List;

/**
 * 用户与认证核心业务接口（U01-U04、A08-A09）。
 */
public interface UserAccountService {

    /**
     * U01 用户注册。
     */
    UserProfileVO register(AuthRequestDTO request);

    /**
     * U02 用户登录并签发 JWT。
     */
    LoginVO login(AuthRequestDTO request);

    /**
     * U03 查询当前登录用户资料。
     */
    UserProfileVO getProfile(Long userId);

    /**
     * U04 更新当前登录用户资料（仅允许昵称与头像）。
     */
    UserProfileVO updateProfile(Long userId, UpdateUserProfileDTO request);

    /**
     * A08 管理员查询全部用户摘要列表。
     */
    List<UserProfileVO> listAllUsers();

    /**
     * A09 管理员停用或恢复用户账号，并同步更新 Redis 状态缓存。
     */
    UserProfileVO updateUserStatus(Long targetUserId, UpdateUserStatusDTO request);
}
