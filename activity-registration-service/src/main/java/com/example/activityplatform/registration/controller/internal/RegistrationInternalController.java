package com.example.activityplatform.registration.controller.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.activityplatform.common.Result;
import com.example.activityplatform.registration.mapper.ActivityRegistrationMapper;
import com.example.activityplatform.registration.pojo.entity.ActivityRegistration;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 报名服务内部 OpenFeign 服务端接口。
 *
 * @folder 内部接口/报名服务
 */
@RestController
@RequestMapping("/internal/v1/registrations")
@RequiredArgsConstructor
public class RegistrationInternalController {

    private static final String ACTIVE_STATUS = "ACTIVE";

    private final ActivityRegistrationMapper registrationMapper;

    /**
     * 查询指定活动当前有效报名人数，供活动服务 U09 修改活动前校验。
     */
    @GetMapping("/active-count/{activityId}")
    public Result<Integer> countActiveRegistrations(@PathVariable("activityId") Long activityId) {
        Long count = registrationMapper.selectCount(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getStatus, ACTIVE_STATUS));
        return Result.success(count == null ? 0 : count.intValue());
    }

    /**
     * 查询指定活动当前有效报名用户 ID 列表，供消息服务批量通知与定时提醒使用。
     */
    @GetMapping("/active-users/{activityId}")
    public Result<List<Long>> listActiveUserIds(@PathVariable("activityId") Long activityId) {
        List<ActivityRegistration> records = registrationMapper.selectList(
                new LambdaQueryWrapper<ActivityRegistration>()
                        .select(ActivityRegistration::getUserId)
                        .eq(ActivityRegistration::getActivityId, activityId)
                        .eq(ActivityRegistration::getStatus, ACTIVE_STATUS));
        List<Long> userIds = records.stream()
                .map(ActivityRegistration::getUserId)
                .distinct()
                .collect(Collectors.toList());
        return Result.success(userIds);
    }
}
