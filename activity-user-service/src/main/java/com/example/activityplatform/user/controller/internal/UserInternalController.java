package com.example.activityplatform.user.controller.internal;

import com.example.activityplatform.api.dto.UserStatusDTO;
import com.example.activityplatform.api.dto.UserSummaryDTO;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.enumeration.UserStatus;
import com.example.activityplatform.user.mapper.UserMapper;
import com.example.activityplatform.user.pojo.entity.User;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户服务内部 OpenFeign 服务端接口。
 *
 * @folder 内部接口/用户服务
 */
@RestController
@RequestMapping("/internal/v1/users")
@RequiredArgsConstructor
public class UserInternalController {

    private final UserMapper userMapper;

    /**
     * 按用户 ID 查询账号角色与状态，供网关回源鉴权使用。
     */
    @GetMapping("/{id}/status")
    public Result<UserStatusDTO> getUserStatus(@PathVariable("id") Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            return Result.error("USER_NOT_FOUND");
        }
        UserStatusDTO dto = new UserStatusDTO();
        dto.setId(user.getId());
        dto.setRoleCode(user.getRoleCode());
        dto.setStatus(UserStatus.valueOf(user.getStatus()));
        return Result.success(dto);
    }

    /**
     * 按用户 ID 列表批量查询昵称与头像，供报名服务 U14 名单聚合使用。
     */
    @PostMapping("/batch-summary")
    public Result<List<UserSummaryDTO>> batchGetUserSummaries(@RequestBody List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Result.success(Collections.emptyList());
        }
        List<User> users = userMapper.selectBatchIds(userIds);
        List<UserSummaryDTO> summaries = users.stream().map(user -> {
            UserSummaryDTO dto = new UserSummaryDTO();
            dto.setId(user.getId());
            dto.setNickname(user.getNickname());
            dto.setAvatarUrl(user.getAvatarUrl());
            return dto;
        }).collect(Collectors.toList());
        return Result.success(summaries);
    }
}
