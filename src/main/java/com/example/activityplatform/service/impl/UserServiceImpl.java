package com.example.activityplatform.service.impl;

import com.example.activityplatform.exception.InvalidUserProfileRequestException;
import com.example.activityplatform.exception.UserNotFoundException;
import com.example.activityplatform.mapper.UserMapper;
import com.example.activityplatform.pojo.dto.UpdateUserProfileDTO;
import com.example.activityplatform.pojo.vo.UserProfileVO;
import com.example.activityplatform.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;

    /**
     * 查询当前登录用户的个人资料，仅读取接口允许返回的字段。
     *
     * @param userId 当前登录用户 ID
     * @return 当前用户可公开查看的资料
     */
    @Override
    @Transactional(readOnly = true)
    public UserProfileVO getMyProfile(Long userId) {
        UserProfileVO profile = userMapper.selectProfileById(userId);
        if (profile == null) {
            throw new UserNotFoundException();
        }
        return profile;
    }

    /**
     * 更新当前登录用户明确提供的昵称或头像，并返回更新后的资料。
     *
     * @param userId 当前登录用户 ID
     * @param request 要更新的资料字段
     * @return 更新后的个人资料
     */
    @Override
    @Transactional
    public UserProfileVO updateMyProfile(Long userId, UpdateUserProfileDTO request) {
        if (request == null || (!request.isNicknameProvided() && !request.isAvatarUrlProvided())) {
            throw new InvalidUserProfileRequestException();
        }

        String nickname = request.getNickname();
        if (request.isNicknameProvided()) {
            if (nickname == null || nickname.isBlank()) {
                throw new InvalidUserProfileRequestException();
            }
            nickname = nickname.trim();
            if (nickname.length() > 32) {
                throw new InvalidUserProfileRequestException();
            }
        }

        String avatarUrl = request.getAvatarUrl();
        if (request.isAvatarUrlProvided() && avatarUrl != null) {
            avatarUrl = avatarUrl.trim();
            if (avatarUrl.isEmpty()) {
                avatarUrl = null;
            } else if (avatarUrl.length() > 512) {
                throw new InvalidUserProfileRequestException();
            }
        }

        userMapper.updateProfile(userId, nickname, request.isNicknameProvided(),
                avatarUrl, request.isAvatarUrlProvided());
        UserProfileVO updatedProfile = userMapper.selectProfileById(userId);
        if (updatedProfile == null) {
            throw new UserNotFoundException();
        }
        return updatedProfile;
    }
}