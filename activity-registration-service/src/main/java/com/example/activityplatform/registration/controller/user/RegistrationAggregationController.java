package com.example.activityplatform.registration.controller.user;

import com.example.activityplatform.common.Result;
import com.example.activityplatform.common.constant.InternalHeaders;
import com.example.activityplatform.registration.pojo.vo.ActivityRegistrationListVO;
import com.example.activityplatform.registration.pojo.vo.MyActivityRegistrationVO;
import com.example.activityplatform.registration.service.RegistrationAggregationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * 报名服务用户端跨服务聚合查询控制器（U14 / U17）。
 *
 * @folder 用户端/报名管理
 */
@RestController
@RequiredArgsConstructor
public class RegistrationAggregationController {

    private final RegistrationAggregationService aggregationService;

    /**
     * U14 查看活动有效报名名单（仅发起人或管理员可访问）。
     */
    @GetMapping("/api/v1/organizer/activities/{id}/registrations")
    public Result<List<ActivityRegistrationListVO>> listActivityRegistrations(
            @PathVariable("id") Long activityId,
            @RequestHeader(InternalHeaders.USER_ID) Long currentUserId,
            @RequestHeader(InternalHeaders.USER_ROLE) String roleCode) {
        return Result.success(aggregationService.listActivityRegistrations(activityId, currentUserId, roleCode));
    }

    /**
     * U17 查看我的报名记录。
     */
    @GetMapping("/api/v1/users/me/registrations")
    public Result<List<MyActivityRegistrationVO>> listMyRegistrations(
            @RequestHeader(InternalHeaders.USER_ID) Long currentUserId) {
        return Result.success(aggregationService.listMyRegistrations(currentUserId));
    }
}
