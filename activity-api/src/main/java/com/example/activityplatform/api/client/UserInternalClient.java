package com.example.activityplatform.api.client;

import com.example.activityplatform.api.dto.UserStatusDTO;
import com.example.activityplatform.api.dto.UserSummaryDTO;
import com.example.activityplatform.common.Result;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * 用户服务内部 OpenFeign 客户端契约。
 */
@FeignClient(name = "activity-user-service", contextId = "userInternalClient")
public interface UserInternalClient {

    /**
     * 按用户 ID 查询账号角色与状态。
     */
    @GetMapping("/internal/v1/users/{id}/status")
    Result<UserStatusDTO> getUserStatus(@PathVariable("id") Long id);

    /**
     * 按用户 ID 列表批量查询昵称与头像摘要。
     */
    @PostMapping("/internal/v1/users/batch-summary")
    Result<List<UserSummaryDTO>> batchGetUserSummaries(@RequestBody List<Long> userIds);
}
