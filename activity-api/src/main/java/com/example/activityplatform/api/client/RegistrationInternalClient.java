package com.example.activityplatform.api.client;

import com.example.activityplatform.common.Result;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 报名服务内部 OpenFeign 客户端契约。
 */
@FeignClient(name = "activity-registration-service", contextId = "registrationInternalClient")
public interface RegistrationInternalClient {

    /**
     * 查询指定活动当前有效报名人数。
     */
    @GetMapping("/internal/v1/registrations/active-count/{activityId}")
    Result<Integer> countActiveRegistrations(@PathVariable("activityId") Long activityId);

    /**
     * 查询指定活动当前有效报名用户 ID 列表。
     */
    @GetMapping("/internal/v1/registrations/active-users/{activityId}")
    Result<List<Long>> listActiveUserIds(@PathVariable("activityId") Long activityId);
}
